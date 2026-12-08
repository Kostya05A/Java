package com.example.repair.application;

import com.example.repair.domain.InvalidRequestException;
import com.example.repair.domain.TicketStatus;

// Shared validation rules for HTTP commands.
// They are applied before repository lookups so an invalid request always
// produces a 400 response regardless of whether the ticket exists.
public final class TicketRequestRules {

    private TicketRequestRules() {
    }

    public static void validateCreate(String deviceName, String issueDescription) {
        requireText(deviceName, "deviceName");
        requireText(issueDescription, "issueDescription");
    }

    public static void validateStatusChange(TicketStatus status, String technicianId, String resolution) {
        if (status == null) {
            throw new InvalidRequestException("status must not be null");
        }
        switch (status) {
            case IN_PROGRESS -> requireText(technicianId, "technicianId");
            case READY -> requireText(resolution, "resolution");
            case RECEIVED, ISSUED -> {
            }
        }
    }

    public static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException(field + " must not be blank");
        }
        return value;
    }
}
