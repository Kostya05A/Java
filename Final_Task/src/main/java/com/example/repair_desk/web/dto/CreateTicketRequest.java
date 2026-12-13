package com.example.repair_desk.web.dto;

import com.example.repair_desk.domain.Priority;

import jakarta.validation.constraints.NotBlank;

public record CreateTicketRequest(
        @NotBlank(message = "deviceName is required") String deviceName,
        @NotBlank(message = "issueDescription is required") String issueDescription,
        Priority priority) {
}
