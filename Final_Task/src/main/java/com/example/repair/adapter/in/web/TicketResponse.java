package com.example.repair.adapter.in.web;

import com.example.repair.domain.Priority;
import com.example.repair.domain.TicketStatus;

import java.time.Instant;

// Response DTO containing every field of the ticket model.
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
