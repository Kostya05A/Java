package com.example.repair_desk.web.dto;

import com.example.repair_desk.domain.TicketStatus;

import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(
        @NotNull(message = "status is required") TicketStatus status,
        String technicianId,
        String resolution) {
}
