package com.example.repair.domain;

import java.util.Objects;

// Repair technician who can be assigned to a ticket.
public record Technician(String id, String name) {

    public Technician {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
    }
}
