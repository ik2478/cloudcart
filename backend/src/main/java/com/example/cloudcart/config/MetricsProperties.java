package com.example.cloudcart.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("cloudcart.metrics")
public record MetricsProperties(boolean enabled, String namespace, Duration step) {
}
