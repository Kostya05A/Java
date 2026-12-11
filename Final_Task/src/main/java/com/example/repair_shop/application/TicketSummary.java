package com.example.repair_shop.application;

import com.example.repair_shop.domain.TicketStatus;

public record TicketSummary(
        String ticketId,
        TicketStatus status,
        Estimate partsAvailability,
        Estimate deliveryEstimate) {
}
