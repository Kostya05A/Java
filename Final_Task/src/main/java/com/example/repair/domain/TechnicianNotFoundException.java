package com.example.repair.domain;

// Signals that a technician with the requested identifier does not exist.
public class TechnicianNotFoundException extends RuntimeException {

    public TechnicianNotFoundException(String technicianId) {
        super("Technician not found: " + technicianId);
    }
}
