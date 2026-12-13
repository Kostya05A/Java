package com.example.repair_desk.infrastructure.persistence;

import org.springframework.stereotype.Repository;

import com.example.repair_desk.domain.Technician;
import com.example.repair_desk.domain.TechnicianRepository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
public class InMemoryTechnicianRepository implements TechnicianRepository {

    private final ConcurrentMap<String, Technician> technicians = new ConcurrentHashMap<>();

    @Override
    public void save(Technician technician) {
        technicians.put(technician.id(), technician);
    }

    @Override
    public Optional<Technician> findById(String id) {
        return Optional.ofNullable(technicians.get(id));
    }

    @Override
    public boolean existsById(String id) {
        return technicians.containsKey(id);
    }

    @Override
    public List<Technician> findAll() {
        return List.copyOf(technicians.values());
    }
}
