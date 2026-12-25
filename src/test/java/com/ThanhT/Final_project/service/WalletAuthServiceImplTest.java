package com.ThanhT.Final_project.service;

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
import com.ThanhT.Final_project.service.implementation.WalletAuthServiceImpl;
import com.ThanhT.Final_project.service.interfaces.CertificateService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.web3j.crypto.ECKeyPair;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletAuthServiceImplTest {

    @Mock
    WalletRepository walletRepository;
    @Mock
    UserRepository userRepository;
    @Mock
    RefreshTokenRepository refreshTokenRepository;
    @Mock
    JwtService jwtService;
    @Mock
    CurrentUserProvider currentUserProvider;
    @Mock
    CertificateService certificateService;

    WalletAuthServiceImpl walletAuthService;

    private void initService() {
        walletAuthService = new WalletAuthServiceImpl(
                walletRepository, userRepository, refreshTokenRepository, jwtService, currentUserProvider, certificateService
        );
    }

    // Actually signs with a random private key - used to really test the ecrecover logic, instead of just mocking it away.
    private record TestWallet(ECKeyPair keyPair, String address) {
    }

    private TestWallet generateTestWallet() throws Exception {
        ECKeyPair keyPair = Keys.createEcKeyPair(SecureRandom.getInstanceStrong());
        String address = ("0x" + Keys.getAddress(keyPair)).toLowerCase();
        return new TestWallet(keyPair, address);
    }

    private String signMessage(String message, ECKeyPair keyPair) {
        Sign.SignatureData sig = Sign.signPrefixedMessage(message.getBytes(StandardCharsets.UTF_8), keyPair);
        byte[] full = new byte[65];
        System.arraycopy(sig.getR(), 0, full, 0, 32);
        System.arraycopy(sig.getS(), 0, full, 32, 32);
        full[64] = sig.getV()[0];
        return Numeric.toHexString(full);
    }

    private String buildMessage(String address, String nonce) {
        return """
                Sign this message to verify wallet ownership on Unideas.

                Address: %s
                Nonce: %s""".formatted(address, nonce);
    }

    // ================= GET MY WALLET =================

    @Test
    void getMyWallet_returnsNullAddress_whenNoWalletLinkedYet() {
        initService();

        UserEntity currentUser = new UserEntity();
        currentUser.setId(1L);

        when(currentUserProvider.getCurrentUser()).thenReturn(currentUser);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.empty());

        WalletStatusResponse result = walletAuthService.getMyWallet();

        assertThat(result.address()).isNull();
        assertThat(result.verified()).isFalse();
    }

    @Test
    void getMyWallet_returnsAddressAndVerifiedFlag_whenLinked() throws Exception {
        initService();

        UserEntity currentUser = new UserEntity();
        currentUser.setId(1L);
        TestWallet testWallet = generateTestWallet();

        WalletEntity wallet = new WalletEntity();
        wallet.setAddress(testWallet.address());
        wallet.setVerifiedAt(LocalDateTime.now());

        when(currentUserProvider.getCurrentUser()).thenReturn(currentUser);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(wallet));

        WalletStatusResponse result = walletAuthService.getMyWallet();

        assertThat(result.address()).isEqualTo(testWallet.address());
        assertThat(result.verified()).isTrue();
    }

    // ================= LINK: REQUEST NONCE =================

    @Test
    void requestLinkNonce_throwsWalletAlreadyLinked_whenAddressBelongsToAnotherUser() throws Exception {
        initService();

        UserEntity currentUser = new UserEntity();
        currentUser.setId(1L);

        UserEntity otherUser = new UserEntity();
        otherUser.setId(2L);

        TestWallet testWallet = generateTestWallet();
        WalletEntity existing = new WalletEntity();
        existing.setUser(otherUser);
        existing.setAddress(testWallet.address());

        when(currentUserProvider.getCurrentUser()).thenReturn(currentUser);
        when(walletRepository.findByAddress(testWallet.address())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> walletAuthService.requestLinkNonce(new WalletLinkNonceRequest(testWallet.address())))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.WALLET_ALREADY_LINKED));
    }

    @Test
    void requestLinkNonce_createsWalletWithFreshNonce_happyPath() throws Exception {
        initService();

        UserEntity currentUser = new UserEntity();
        currentUser.setId(1L);
        TestWallet testWallet = generateTestWallet();

        when(currentUserProvider.getCurrentUser()).thenReturn(currentUser);
        when(walletRepository.findByAddress(testWallet.address())).thenReturn(Optional.empty());
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(walletRepository.save(any(WalletEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        WalletNonceResponse response = walletAuthService.requestLinkNonce(new WalletLinkNonceRequest(testWallet.address()));

        assertThat(response.message()).contains(testWallet.address());
        assertThat(response.message()).contains("Nonce:");
        verify(walletRepository).save(any(WalletEntity.class));
    }

    // ================= LINK: VERIFY =================

    @Test
    void verifyLink_throwsNonceNotFound_whenNoWalletRowExists() {
        initService();

        UserEntity currentUser = new UserEntity();
        currentUser.setId(1L);

        when(currentUserProvider.getCurrentUser()).thenReturn(currentUser);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> walletAuthService.verifyLink(new WalletLinkVerifyRequest("0xdead")))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.WALLET_NONCE_NOT_FOUND));
    }

    @Test
    void verifyLink_throwsNonceExpired_whenPastExpiry() throws Exception {
        initService();

        UserEntity currentUser = new UserEntity();
        currentUser.setId(1L);
        TestWallet testWallet = generateTestWallet();

        WalletEntity wallet = new WalletEntity();
        wallet.setUser(currentUser);
        wallet.setAddress(testWallet.address());
        wallet.setNonce("abc123");
        wallet.setNonceExpiresAt(LocalDateTime.now().minusMinutes(1));

        when(currentUserProvider.getCurrentUser()).thenReturn(currentUser);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(wallet));

        assertThatThrownBy(() -> walletAuthService.verifyLink(new WalletLinkVerifyRequest("0xdead")))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.WALLET_NONCE_EXPIRED));
    }

    @Test
    void verifyLink_throwsInvalidSignature_whenSignedByDifferentKey() throws Exception {
        initService();

        UserEntity currentUser = new UserEntity();
        currentUser.setId(1L);
        TestWallet owner = generateTestWallet();
        TestWallet attacker = generateTestWallet();

        WalletEntity wallet = new WalletEntity();
        wallet.setUser(currentUser);
        wallet.setAddress(owner.address());
        wallet.setNonce("abc123");
        wallet.setNonceExpiresAt(LocalDateTime.now().plusMinutes(5));

        when(currentUserProvider.getCurrentUser()).thenReturn(currentUser);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(wallet));

        String message = buildMessage(owner.address(), "abc123");
        String wrongSignature = signMessage(message, attacker.keyPair());

        assertThatThrownBy(() -> walletAuthService.verifyLink(new WalletLinkVerifyRequest(wrongSignature)))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.WALLET_INVALID_SIGNATURE));

        assertThat(wallet.getVerifiedAt()).isNull();
    }

    @Test
    void verifyLink_marksVerified_whenSignatureMatchesAddress_happyPath() throws Exception {
        initService();

        UserEntity currentUser = new UserEntity();
        currentUser.setId(1L);
        TestWallet testWallet = generateTestWallet();

        WalletEntity wallet = new WalletEntity();
        wallet.setUser(currentUser);
        wallet.setAddress(testWallet.address());
        wallet.setNonce("abc123");
        wallet.setNonceExpiresAt(LocalDateTime.now().plusMinutes(5));

        when(currentUserProvider.getCurrentUser()).thenReturn(currentUser);
        when(walletRepository.findByUserId(1L)).thenReturn(Optional.of(wallet));
        when(walletRepository.save(any(WalletEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        String message = buildMessage(testWallet.address(), "abc123");
        String signature = signMessage(message, testWallet.keyPair());

        walletAuthService.verifyLink(new WalletLinkVerifyRequest(signature));

        assertThat(wallet.getVerifiedAt()).isNotNull();
        assertThat(wallet.getNonce()).isNotEqualTo("abc123"); // nonce has been rotated
        assertThat(wallet.getNonceExpiresAt()).isNull();
    }

    // ================= WEB3 LOGIN =================

    @Test
    void requestWeb3Nonce_throwsWalletNotFound_whenAddressNeverLinked() throws Exception {
        initService();
        TestWallet testWallet = generateTestWallet();

        when(walletRepository.findByAddress(testWallet.address())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> walletAuthService.requestWeb3Nonce(new Web3NonceRequest(testWallet.address())))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.WALLET_NOT_FOUND));
    }

    @Test
    void requestWeb3Nonce_throwsWalletNotFound_whenWalletLinkedButNotYetVerified() throws Exception {
        initService();
        TestWallet testWallet = generateTestWallet();

        WalletEntity wallet = new WalletEntity();
        wallet.setAddress(testWallet.address());
        wallet.setVerifiedAt(null); // never verified before

        when(walletRepository.findByAddress(testWallet.address())).thenReturn(Optional.of(wallet));

        assertThatThrownBy(() -> walletAuthService.requestWeb3Nonce(new Web3NonceRequest(testWallet.address())))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(ErrorCode.WALLET_NOT_FOUND));
    }

    @Test
    void verifyWeb3Login_returnsAuthResponse_happyPath() throws Exception {
        initService();

        UserEntity user = new UserEntity();
        user.setId(9L);
        TestWallet testWallet = generateTestWallet();

        WalletEntity wallet = new WalletEntity();
        wallet.setUser(user);
        wallet.setAddress(testWallet.address());
        wallet.setVerifiedAt(LocalDateTime.now().minusDays(1));
        wallet.setNonce("xyz789");
        wallet.setNonceExpiresAt(LocalDateTime.now().plusMinutes(5));

        when(walletRepository.findByAddress(testWallet.address())).thenReturn(Optional.of(wallet));
        when(walletRepository.save(any(WalletEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.generateAccessToken(user)).thenReturn("access-token-123");
        when(refreshTokenRepository.save(any(RefreshTokenEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        String message = buildMessage(testWallet.address(), "xyz789");
        String signature = signMessage(message, testWallet.keyPair());

        AuthResponse result = walletAuthService.verifyWeb3Login(new Web3VerifyRequest(testWallet.address(), signature));

        assertThat(result.accessToken()).isEqualTo("access-token-123");
        assertThat(result.refreshToken()).isNotBlank();
        verify(userRepository).save(user);
    }
}
