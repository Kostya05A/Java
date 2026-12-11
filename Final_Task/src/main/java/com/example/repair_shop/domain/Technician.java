package com.example.repair_shop.domain;

import java.util.Objects;

public record Technician(String id, String name) {

    public Technician {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        if (id.isBlank() || name.isBlank()) {
            throw new IllegalArgumentException("Technician id and name must not be blank");
        }
    }
}
