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

    // Nguoi dung DA dang nhap (JWT thuong) muon lien ket vi cua ho voi tai khoan hien tai.
    WalletNonceResponse requestLinkNonce(WalletLinkNonceRequest request);

    void verifyLink(WalletLinkVerifyRequest request);

    // Dang nhap thang bang vi (khong can username/password) - chi hoat dong voi vi DA lien ket truoc do.
    WalletNonceResponse requestWeb3Nonce(Web3NonceRequest request);

    AuthResponse verifyWeb3Login(Web3VerifyRequest request);
}
