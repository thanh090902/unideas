package com.ThanhT.Final_project.dto.response;

// message is the exact string the client must have the wallet sign (e.g. MetaMask personal_sign) - the nonce is already embedded in it.
public record WalletNonceResponse(
        String message
) {
}
