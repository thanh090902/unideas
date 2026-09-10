package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.NotBlank;

public record WalletLinkVerifyRequest(

        @NotBlank
        String signature
) {
}
