package com.example.repair.adapter.in.web;

import com.example.repair.domain.Priority;
import jakarta.validation.constraints.NotBlank;

// Request body for accepting a device for repair.
public record CreateTicketRequest(
        @NotBlank String deviceName,
        @NotBlank String issueDescription,
        Priority priority) {
}
