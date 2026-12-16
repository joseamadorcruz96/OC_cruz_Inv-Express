package com.opticacruz.inventario.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Arrays;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Cors cors,
        Jwt jwt,
        Operators operators,
        Gemini gemini,
        Inventario inventario
) {
    public record Cors(String allowedOrigins) {
        public List<String> originList() {
            if (allowedOrigins == null || allowedOrigins.isBlank()) {
                return List.of();
            }
            return Arrays.stream(allowedOrigins.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .toList();
        }
    }

    public record Jwt(String secret, int expirationDays) {}

    public record Operators(
            String adminUser,
            String adminPasswordHash,
            String operatorUser,
            String operatorPasswordHash
    ) {}

    public record Gemini(
            String apiKey,
            String model,
            String baseUrl,
            int timeoutSeconds
    ) {}

    public record Inventario(int stockBajoUmbral) {}
}
