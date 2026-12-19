package com.ThanhT.Final_project.dto.response;

public record WalletStatusResponse(
        String address,
        boolean verified
) {
}
