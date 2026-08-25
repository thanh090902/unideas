package com.ThanhT.Final_project.dto.response;

public record VideoPresignResponse(
        Long videoId,
        String s3PresignedPutUrl
) {
}
