package com.ThanhT.Final_project.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record Web3VerifyRequest(

        @NotBlank
        @Pattern(regexp = "(?i)^0x[0-9a-fA-F]{40}$", message = "Invalid wallet address")
        String walletAddress,

        @NotBlank
        String signature
) {
}
