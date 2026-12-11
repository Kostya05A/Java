package com.example.repair_shop.domain;

import java.time.Instant;
import java.util.Objects;

public record Ticket(
        String id,
        String deviceName,
        String issueDescription,
        Priority priority,
        TicketStatus status,
        Instant receivedAt,
        Instant repairDeadline,
        String technicianId,
        String resolution) {

    public Ticket {
        requireText(id, "Ticket id is required");
        requireText(deviceName, "Device name is required");
        requireText(issueDescription, "Issue description is required");
        Objects.requireNonNull(priority, "Priority is required");
        Objects.requireNonNull(status, "Status is required");
        Objects.requireNonNull(receivedAt, "Received time is required");
        Objects.requireNonNull(repairDeadline, "Repair deadline is required");
    }

    public static Ticket receive(
            String id,
            String deviceName,
            String issueDescription,
            Priority priority,
            Instant receivedAt,
            RepairSla sla) {
        Priority effectivePriority = priority == null ? Priority.NORMAL : priority;
        Instant deadline = sla.deadlineFor(receivedAt, effectivePriority);
        return new Ticket(
                id,
                deviceName,
                issueDescription,
                effectivePriority,
                TicketStatus.RECEIVED,
                receivedAt,
                deadline,
                null,
                null);
    }

    public Ticket transitionTo(TicketStatus target, String technicianId, String resolution) {
        Objects.requireNonNull(target, "Target status is required");
        return switch (target) {
            case IN_PROGRESS -> assignTechnician(technicianId);
            case READY -> completeRepair(resolution);
            case ISSUED -> issue();
            case RECEIVED -> throw invalidTransition(target);
        };
    }

    public boolean isOverdue(Instant now) {
        Objects.requireNonNull(now, "Current time is required");
        return (status == TicketStatus.RECEIVED || status == TicketStatus.IN_PROGRESS)
                && now.isAfter(repairDeadline);
    }

    private Ticket assignTechnician(String technicianId) {
        requireState(TicketStatus.RECEIVED, TicketStatus.IN_PROGRESS);
        requireText(technicianId, "Technician id is required");
        return new Ticket(
                id,
                deviceName,
                issueDescription,
                priority,
                TicketStatus.IN_PROGRESS,
                receivedAt,
                repairDeadline,
                technicianId,
                resolution);
    }

    private Ticket completeRepair(String resolution) {
        requireState(TicketStatus.IN_PROGRESS, TicketStatus.READY);
        requireText(resolution, "Resolution is required");
        return new Ticket(
                id,
                deviceName,
                issueDescription,
                priority,
                TicketStatus.READY,
                receivedAt,
                repairDeadline,
                technicianId,
                resolution);
    }

    private Ticket issue() {
        requireState(TicketStatus.READY, TicketStatus.ISSUED);
        return new Ticket(
                id,
                deviceName,
                issueDescription,
                priority,
                TicketStatus.ISSUED,
                receivedAt,
                repairDeadline,
                technicianId,
                resolution);
    }

    private void requireState(TicketStatus expected, TicketStatus target) {
        if (status != expected) {
            throw invalidTransition(target);
        }
    }

    private InvalidTransitionException invalidTransition(TicketStatus target) {
        return new InvalidTransitionException(
                "Cannot change ticket " + id + " from " + status + " to " + target);
    }

    private static void requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }
}
