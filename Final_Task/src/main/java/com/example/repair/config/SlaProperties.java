package com.example.repair.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

// Binds repair.sla.* YAML values as durations and validates them at
// application startup.
@Validated
@ConfigurationProperties(prefix = "repair.sla")
public class SlaProperties {

    @NotNull
    private Duration normal;

    @NotNull
    private Duration urgent;

    public Duration getNormal() {
        return normal;
    }

    public void setNormal(Duration normal) {
        this.normal = normal;
    }

    public Duration getUrgent() {
        return urgent;
    }

    public void setUrgent(Duration urgent) {
        this.urgent = urgent;
    }

    @AssertTrue(message = "repair.sla.normal must be a positive duration")
    public boolean isNormalPositive() {
        return normal == null || (!normal.isZero() && !normal.isNegative());
    }

    @AssertTrue(message = "repair.sla.urgent must be a positive duration")
    public boolean isUrgentPositive() {
        return urgent == null || (!urgent.isZero() && !urgent.isNegative());
    }

    // Invalid combinations stop the context from starting.
    @AssertTrue(message = "repair.sla.urgent must be shorter than repair.sla.normal")
    public boolean isUrgentShorterThanNormal() {
        return urgent == null || normal == null || urgent.compareTo(normal) < 0;
    }
}
