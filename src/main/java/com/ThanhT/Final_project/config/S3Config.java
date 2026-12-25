package com.ThanhT.Final_project.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
public class S3Config {

    @Value("${app.aws.region}")
    private String region;

    @Bean
    public S3Presigner s3Presigner() {
        // Credentials come from the default chain (env var / IAM role on App Runner) - never hardcode keys.
        return S3Presigner.builder()
                .region(Region.of(region))
                .build();
    }

    // Used for the backend to write a file directly to S3 (e.g. certificate JSON metadata) - unlike
    // S3Presigner (which only generates a URL for the CLIENT to upload/download). See CertificateServiceImpl.
    @Bean
    public S3Client s3Client() {
        return S3Client.builder()
                .region(Region.of(region))
                .build();
    }
}
