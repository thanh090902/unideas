package com.ThanhT.Final_project.dto.response;

// message la nguyen van chuoi client phai dua cho vi ky (vd MetaMask personal_sign) - da nhung san nonce.
public record WalletNonceResponse(
        String message
) {
}
