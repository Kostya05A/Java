package com.example.repair.adapter.out.memory;

import com.example.repair.domain.Ticket;
import com.example.repair.domain.TicketRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

// Thread-safe in-memory ticket storage.
// The Java ConcurrentMap provides the atomic compare-and-set used
// by the assignment workflow.
@Repository
public class InMemoryTicketRepository implements TicketRepository {

    private final ConcurrentMap<String, Ticket> tickets = new ConcurrentHashMap<>();

    @Override
    public void save(Ticket ticket) {
        tickets.put(ticket.id(), ticket);
    }

    @Override
    public Optional<Ticket> findById(String id) {
        return Optional.ofNullable(tickets.get(id));
    }

    @Override
    public List<Ticket> findAll() {
        return List.copyOf(tickets.values());
    }

    @Override
    public boolean replace(String id, Ticket expected, Ticket updated) {
        // ConcurrentHashMap.replace is atomic and only succeeds when the stored
        // value still equals the snapshot read before the transition.
        return tickets.replace(id, expected, updated);
    }
}
