package com.example.repair_desk.infrastructure.persistence;

import org.springframework.stereotype.Repository;

import com.example.repair_desk.domain.Ticket;
import com.example.repair_desk.domain.TicketRepository;
import com.example.repair_desk.domain.TicketStatus;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;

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
    public boolean replaceIfStatus(String id, TicketStatus expectedStatus, Ticket updatedTicket) {
        AtomicBoolean replaced = new AtomicBoolean(false);
        tickets.computeIfPresent(id, (ticketId, current) -> {
            if (current.status() == expectedStatus) {
                replaced.set(true);
                return updatedTicket;
            }
            return current;
        });
        return replaced.get();
    }
}
