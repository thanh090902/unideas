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
        // Credentials lay tu default chain (env var / IAM role tren App Runner) - khong hardcode key.
        return S3Presigner.builder()
                .region(Region.of(region))
                .build();
    }

    // Dung de backend tu ghi thang 1 file (vd JSON metadata chung chi) len S3 - khac voi S3Presigner
    // (chi sinh URL de CLIENT tu upload/tai). Xem CertificateServiceImpl.
    @Bean
    public S3Client s3Client() {
        return S3Client.builder()
                .region(Region.of(region))
                .build();
    }
}
