package com.example.repair.domain;

// Signals that a ticket with the requested identifier does not exist.
public class TicketNotFoundException extends RuntimeException {

    public TicketNotFoundException(String ticketId) {
        super("Ticket not found: " + ticketId);
    }
}
