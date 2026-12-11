package com.example.repair_shop.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Objects;

@ConfigurationProperties(prefix = "repair.security")
public record SecurityProperties(
        String technicianUsername,
        String technicianPassword,
        String managerUsername,
        String managerPassword) {

    public SecurityProperties {
        requireText(technicianUsername, "repair.security.technician-username is required");
        requireText(technicianPassword, "repair.security.technician-password is required");
        requireText(managerUsername, "repair.security.manager-username is required");
        requireText(managerPassword, "repair.security.manager-password is required");
    }

    private static void requireText(String value, String message) {
        Objects.requireNonNull(value, message);
        if (value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }
}
