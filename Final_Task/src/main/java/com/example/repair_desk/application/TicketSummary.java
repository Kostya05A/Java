package com.example.repair_desk.application;

import com.example.repair_desk.domain.TicketStatus;

public record TicketSummary(
        String ticketId,
        TicketStatus status,
        Estimate partsAvailability,
        Estimate deliveryEstimate) {
}
