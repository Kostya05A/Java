package com.example.repair_desk.web.dto;

import java.time.Instant;

import com.example.repair_desk.domain.Priority;
import com.example.repair_desk.domain.TicketStatus;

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
