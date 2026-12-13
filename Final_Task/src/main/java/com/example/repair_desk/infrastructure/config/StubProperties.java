package com.example.repair_desk.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "repair.stubs")
public record StubProperties(
        boolean enabled,
        int partsPort,
        int deliveryPort,
        Duration partsDelay,
        Duration deliveryDelay) {
}
