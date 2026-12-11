package com.example.repair_shop.application;

public class TicketNotFoundException extends RuntimeException {

    public TicketNotFoundException(String id) {
        super("Ticket not found: " + id);
    }
}
