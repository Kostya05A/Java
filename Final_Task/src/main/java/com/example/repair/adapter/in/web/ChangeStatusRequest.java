package com.example.repair.adapter.in.web;

import com.example.repair.domain.TicketStatus;
import jakarta.validation.constraints.NotNull;

// Request body for a ticket status transition.
// technicianId is required for IN_PROGRESS and resolution
// for READY; the condition is enforced by the controller.
public record ChangeStatusRequest(
        @NotNull TicketStatus status,
        String technicianId,
        String resolution) {
}
