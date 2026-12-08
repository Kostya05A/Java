package com.example.repair.domain;

// Signals a skipped, repeated, reverse or concurrently lost status transition.
public class InvalidTransitionException extends RuntimeException {

    public InvalidTransitionException(String ticketId, TicketStatus current, TicketStatus target) {
        super("Cannot move ticket %s from %s to %s".formatted(ticketId, current, target));
    }
}
