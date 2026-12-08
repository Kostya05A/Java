package com.example.repair.domain;

import java.util.List;
import java.util.Optional;

// Persistence port for technicians who can be assigned to tickets.
public interface TechnicianRepository {

    void save(Technician technician);

    Optional<Technician> findById(String id);

    List<Technician> findAll();
}
