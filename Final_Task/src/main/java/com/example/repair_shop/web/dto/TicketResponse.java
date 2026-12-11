package com.example.repair_shop.web.dto;

import com.example.repair_shop.domain.Priority;
import com.example.repair_shop.domain.TicketStatus;

import java.time.Instant;

public record TicketResponse(
        String id,
        String deviceName,
        String issueDescription,
        Priority priority,
        TicketStatus status,
        Instant receivedAt,
        Instant repairDeadline,
        String technicianId,
        String resolution) {
}
