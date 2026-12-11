package com.example.repair_shop.domain;

import java.util.List;
import java.util.Optional;

public interface TicketRepository {

    void save(Ticket ticket);

    Optional<Ticket> findById(String id);

    List<Ticket> findAll();

    boolean replaceIfStatus(String id, TicketStatus expectedStatus, Ticket updatedTicket);
}
