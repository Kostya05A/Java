package com.example.repair_shop.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;

@ConfigurationProperties(prefix = "repair.summary")
public record SummaryProperties(URI partsUrl, URI deliveryUrl, Duration timeout) {

    public SummaryProperties {
        Objects.requireNonNull(partsUrl, "repair.summary.parts-url is required");
        Objects.requireNonNull(deliveryUrl, "repair.summary.delivery-url is required");
        Objects.requireNonNull(timeout, "repair.summary.timeout is required");
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("repair.summary.timeout must be positive");
        }
    }
}
