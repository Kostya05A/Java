package com.example.repair.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

// Repair time limits for normal and urgent priorities.
// This is the single place where the repair deadline is calculated so that
// every ticket uses the same SLA rules.
public record RepairSla(Duration normal, Duration urgent) {

    public RepairSla {
        Objects.requireNonNull(normal, "normal SLA must not be null");
        Objects.requireNonNull(urgent, "urgent SLA must not be null");
        if (normal.isZero() || normal.isNegative()) {
            throw new IllegalArgumentException("Normal SLA must be positive");
        }
        if (urgent.isZero() || urgent.isNegative()) {
            throw new IllegalArgumentException("Urgent SLA must be positive");
        }
        if (urgent.compareTo(normal) >= 0) {
            throw new IllegalArgumentException("Urgent SLA must be shorter than normal SLA");
        }
    }

    public Duration durationFor(Priority priority) {
        return priority == Priority.URGENT ? urgent : normal;
    }

    public Instant deadlineFor(Priority priority, Instant receivedAt) {
        return receivedAt.plus(durationFor(priority));
    }
}
