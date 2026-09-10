package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.config.JwtService;
import com.ThanhT.Final_project.dto.request.Web3NonceRequest;
import com.ThanhT.Final_project.dto.request.Web3VerifyRequest;
import com.ThanhT.Final_project.dto.request.WalletLinkNonceRequest;
import com.ThanhT.Final_project.dto.request.WalletLinkVerifyRequest;
import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.dto.response.WalletNonceResponse;
import com.ThanhT.Final_project.dto.response.WalletStatusResponse;
import com.ThanhT.Final_project.entities.auth.RefreshTokenEntity;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.auth.WalletEntity;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.repositories.auth.RefreshTokenRepository;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.repositories.auth.WalletRepository;
import com.ThanhT.Final_project.service.interfaces.WalletAuthService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class WalletAuthServiceImpl implements WalletAuthService {

    private static final long REFRESH_TOKEN_TTL_DAYS = 7;
    private static final long NONCE_TTL_MINUTES = 5;

    WalletRepository walletRepository;
    UserRepository userRepository;
    RefreshTokenRepository refreshTokenRepository;
    JwtService jwtService;
    CurrentUserProvider currentUserProvider;

    // ================= GET MY WALLET STATUS =================
    @Override
    @Transactional
    public WalletStatusResponse getMyWallet() {
        UserEntity currentUser = currentUserProvider.getCurrentUser();
        return walletRepository.findByUserId(currentUser.getId())
                .map(w -> new WalletStatusResponse(w.getAddress(), w.getVerifiedAt() != null))
                .orElseGet(() -> new WalletStatusResponse(null, false));
    }

    // ================= LINK: REQUEST NONCE =================
    @Override
    @Transactional
    public WalletNonceResponse requestLinkNonce(WalletLinkNonceRequest request) {

        UserEntity currentUser = currentUserProvider.getCurrentUser();
        String address = normalize(request.walletAddress());

        walletRepository.findByAddress(address).ifPresent(existing -> {
            if (!existing.getUser().getId().equals(currentUser.getId())) {
                throw new AppException(ErrorCode.WALLET_ALREADY_LINKED);
            }
        });

        WalletEntity wallet = walletRepository.findByUserId(currentUser.getId())
                .orElseGet(WalletEntity::new);
        wallet.setUser(currentUser);
        wallet.setAddress(address);

        String nonce = generateNonce();
        wallet.setNonce(nonce);
        wallet.setNonceExpiresAt(LocalDateTime.now().plusMinutes(NONCE_TTL_MINUTES));
        walletRepository.save(wallet);

        return new WalletNonceResponse(buildMessage(address, nonce));
    }

    // ================= LINK: VERIFY SIGNATURE =================
    @Override
    @Transactional
    public void verifyLink(WalletLinkVerifyRequest request) {

        UserEntity currentUser = currentUserProvider.getCurrentUser();
        WalletEntity wallet = walletRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new AppException(ErrorCode.WALLET_NONCE_NOT_FOUND));

        requireFreshNonce(wallet);

        String message = buildMessage(wallet.getAddress(), wallet.getNonce());
        String recovered = recoverAddress(message, request.signature());

        if (!recovered.equalsIgnoreCase(wallet.getAddress())) {
            throw new AppException(ErrorCode.WALLET_INVALID_SIGNATURE);
        }

        wallet.setVerifiedAt(LocalDateTime.now());
        rotateNonce(wallet);
        walletRepository.save(wallet);

        // TODO (Ngay 13-15, Module 04): sau khi lien ket vi thanh cong o day, kich hoat lai mint cho
        // cac CertificateEntity dang PENDING_WALLET cua user nay - se noi voi CertificateService khi
        // service do ton tai, tranh tao ha tang goi mot service chua duoc xay.
    }

    // ================= WEB3 LOGIN: REQUEST NONCE =================
    @Override
    @Transactional
    public WalletNonceResponse requestWeb3Nonce(Web3NonceRequest request) {

        String address = normalize(request.walletAddress());
        WalletEntity wallet = requireVerifiedWallet(address);

        String nonce = generateNonce();
        wallet.setNonce(nonce);
        wallet.setNonceExpiresAt(LocalDateTime.now().plusMinutes(NONCE_TTL_MINUTES));
        walletRepository.save(wallet);

        return new WalletNonceResponse(buildMessage(address, nonce));
    }

    // ================= WEB3 LOGIN: VERIFY SIGNATURE =================
    @Override
    @Transactional
    public AuthResponse verifyWeb3Login(Web3VerifyRequest request) {

        String address = normalize(request.walletAddress());
        WalletEntity wallet = requireVerifiedWallet(address);

        requireFreshNonce(wallet);

        String message = buildMessage(address, wallet.getNonce());
        String recovered = recoverAddress(message, request.signature());

        if (!recovered.equalsIgnoreCase(address)) {
            throw new AppException(ErrorCode.WALLET_INVALID_SIGNATURE);
        }

        rotateNonce(wallet);
        walletRepository.save(wallet);

        UserEntity user = wallet.getUser();
        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        String accessToken = jwtService.generateAccessToken(user);
        RefreshTokenEntity refreshToken = createRefreshToken(user);

        return new AuthResponse(accessToken, refreshToken.getToken());
    }

    // ================= HELPER =================

    private WalletEntity requireVerifiedWallet(String address) {
        return walletRepository.findByAddress(address)
                .filter(w -> w.getVerifiedAt() != null)
                .orElseThrow(() -> new AppException(ErrorCode.WALLET_NOT_FOUND));
    }

    private void requireFreshNonce(WalletEntity wallet) {
        if (wallet.getNonce() == null || wallet.getNonceExpiresAt() == null
                || wallet.getNonceExpiresAt().isBefore(LocalDateTime.now())) {
            throw new AppException(ErrorCode.WALLET_NONCE_EXPIRED);
        }
    }

    // Xoay nonce sau moi lan verify thanh cong - chu ky da dung khong the "phat lai" de verify them lan nua.
    private void rotateNonce(WalletEntity wallet) {
        wallet.setNonce(generateNonce());
        wallet.setNonceExpiresAt(null);
    }

    private String normalize(String address) {
        return address.toLowerCase();
    }

    private String generateNonce() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private String buildMessage(String address, String nonce) {
        return """
                Sign this message to verify wallet ownership on Unideas.

                Address: %s
                Nonce: %s""".formatted(address, nonce);
    }

    // Xac thuc chu ky kieu personal_sign (MetaMask) - Sign.signedPrefixedMessageToKey tu ap dung
    // tien to "\x19Ethereum Signed Message:\n<do dai>" truoc khi ecrecover, dung format MetaMask dung.
    private String recoverAddress(String message, String signatureHex) {
        try {
            byte[] messageBytes = message.getBytes(StandardCharsets.UTF_8);
            byte[] signatureBytes = Numeric.hexStringToByteArray(signatureHex);
            if (signatureBytes.length != 65) {
                throw new AppException(ErrorCode.WALLET_INVALID_SIGNATURE);
            }

            byte v = signatureBytes[64];
            if (v < 27) v += 27;
            byte[] r = Arrays.copyOfRange(signatureBytes, 0, 32);
            byte[] s = Arrays.copyOfRange(signatureBytes, 32, 64);

            BigInteger publicKey = Sign.signedPrefixedMessageToKey(messageBytes, new Sign.SignatureData(v, r, s));
            return "0x" + Keys.getAddress(publicKey);
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new AppException(ErrorCode.WALLET_INVALID_SIGNATURE);
        }
    }

    private RefreshTokenEntity createRefreshToken(UserEntity user) {
        RefreshTokenEntity token = new RefreshTokenEntity();
        token.setUser(user);
        token.setToken(UUID.randomUUID().toString());
        token.setExpiryDate(LocalDateTime.now().plusDays(REFRESH_TOKEN_TTL_DAYS));
        token.setRevoked(false);
        return refreshTokenRepository.save(token);
    }
}
