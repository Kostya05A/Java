package com.example.repair.adapter.out.memory;

import com.example.repair.domain.Technician;
import com.example.repair.domain.TechnicianRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

// Thread-safe in-memory storage for technicians.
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
    public List<Technician> findAll() {
        return List.copyOf(technicians.values());
    }
}
