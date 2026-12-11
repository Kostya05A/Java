package com.example.repair_shop.application;

public class TechnicianNotFoundException extends RuntimeException {

    public TechnicianNotFoundException(String id) {
        super("Technician not found: " + id);
    }
}
