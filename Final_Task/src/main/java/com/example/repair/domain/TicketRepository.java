package com.example.repair.domain;

import java.util.List;
import java.util.Optional;

// Persistence port for repair tickets.
// The #replace(String, Ticket, Ticket) operation is the key
// primitive for atomic status changes: it must succeed only when the stored
// ticket still equals the expected snapshot.
public interface TicketRepository {

    void save(Ticket ticket);

    Optional<Ticket> findById(String id);

    List<Ticket> findAll();

    // Atomically replaces the stored ticket when it is still equal to the expected snapshot.
    // @return true when the replacement was applied, false when another update won the race
    boolean replace(String id, Ticket expected, Ticket updated);
}
