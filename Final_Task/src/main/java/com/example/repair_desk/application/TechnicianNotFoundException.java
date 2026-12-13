package com.example.repair_desk.application;

public class TechnicianNotFoundException extends RuntimeException {

    public TechnicianNotFoundException(String id) {
        super("Technician not found: " + id);
    }
}
