package com.example.repair_desk.domain;

import java.util.List;
import java.util.Optional;

public interface TechnicianRepository {

    void save(Technician technician);

    Optional<Technician> findById(String id);

    boolean existsById(String id);

    List<Technician> findAll();
}
