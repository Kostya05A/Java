package com.example.repair_shop.web.dto;

import com.example.repair_shop.domain.Priority;
import jakarta.validation.constraints.NotBlank;

public record CreateTicketRequest(
        @NotBlank(message = "deviceName is required") String deviceName,
        @NotBlank(message = "issueDescription is required") String issueDescription,
        Priority priority) {
}
