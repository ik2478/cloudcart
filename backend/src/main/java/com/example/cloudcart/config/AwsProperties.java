package com.example.cloudcart.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("cloudcart.aws")
public record AwsProperties(
        String endpoint,
        String region,
        String caBundle,
        boolean allowRealAws,
        String tableName,
        String bucketName) {

    public boolean hasEndpoint() {
        return endpoint != null && !endpoint.isBlank();
    }

    public boolean hasCaBundle() {
        return caBundle != null && !caBundle.isBlank();
    }
}
