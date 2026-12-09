package com.motivir.store.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        CorsProperties cors,
        AdminProperties admin
) {
    public record CorsProperties(String allowedOrigin) {}

    public record AdminProperties(String email, String password) {}
}

