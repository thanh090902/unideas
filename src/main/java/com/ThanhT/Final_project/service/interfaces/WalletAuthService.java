package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.request.Web3NonceRequest;
import com.ThanhT.Final_project.dto.request.Web3VerifyRequest;
import com.ThanhT.Final_project.dto.request.WalletLinkNonceRequest;
import com.ThanhT.Final_project.dto.request.WalletLinkVerifyRequest;
import com.ThanhT.Final_project.dto.response.AuthResponse;
import com.ThanhT.Final_project.dto.response.WalletNonceResponse;
import com.ThanhT.Final_project.dto.response.WalletStatusResponse;

public interface WalletAuthService {

    WalletStatusResponse getMyWallet();

    // A user who is ALREADY logged in (regular JWT) wants to link their wallet to the current account.
    WalletNonceResponse requestLinkNonce(WalletLinkNonceRequest request);

    void verifyLink(WalletLinkVerifyRequest request);

    // Direct wallet login (no username/password needed) - only works with a wallet that was already linked before.
    WalletNonceResponse requestWeb3Nonce(Web3NonceRequest request);

    AuthResponse verifyWeb3Login(Web3VerifyRequest request);
}
