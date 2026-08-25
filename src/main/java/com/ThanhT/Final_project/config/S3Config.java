package com.ThanhT.Final_project.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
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
}
