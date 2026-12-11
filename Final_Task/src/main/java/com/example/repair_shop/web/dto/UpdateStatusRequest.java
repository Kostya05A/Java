package com.example.repair_shop.web.dto;

import com.example.repair_shop.domain.TicketStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(
        @NotNull(message = "status is required") TicketStatus status,
        String technicianId,
        String resolution) {
}
