package com.example.repair_shop.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public record RepairSla(Duration normal, Duration urgent) {

    public RepairSla {
        Objects.requireNonNull(normal, "normal duration is required");
        Objects.requireNonNull(urgent, "urgent duration is required");
        if (normal.isZero() || normal.isNegative()) {
            throw new IllegalArgumentException("Normal repair SLA must be positive");
        }
        if (urgent.isZero() || urgent.isNegative()) {
            throw new IllegalArgumentException("Urgent repair SLA must be positive");
        }
        if (urgent.compareTo(normal) >= 0) {
            throw new IllegalArgumentException("Urgent repair SLA must be shorter than normal repair SLA");
        }
    }

    public Duration durationFor(Priority priority) {
        Objects.requireNonNull(priority, "priority");
        return priority == Priority.URGENT ? urgent : normal;
    }

    public Instant deadlineFor(Instant receivedAt, Priority priority) {
        Objects.requireNonNull(receivedAt, "receivedAt");
        return receivedAt.plus(durationFor(priority));
    }
}
