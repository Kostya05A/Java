package com.example.repair.domain;

import java.time.Instant;
import java.util.Objects;

// Immutable repair ticket.
// Every state transition validates that only the next workflow status can be
// reached and returns a new ticket instance. The stored deadline is calculated
// once on creation and never changes afterwards.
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
        // Enforce the invariants required by each status.
        Objects.requireNonNull(id, "id must not be null");
        requireText(deviceName, "deviceName");
        requireText(issueDescription, "issueDescription");
        Objects.requireNonNull(priority, "priority must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(receivedAt, "receivedAt must not be null");
        Objects.requireNonNull(repairDeadline, "repairDeadline must not be null");
        if (status != TicketStatus.RECEIVED) {
            requireText(technicianId, "technicianId");
        }
        if (status == TicketStatus.READY || status == TicketStatus.ISSUED) {
            requireText(resolution, "resolution");
        }
    }

    // Creates a new ticket in TicketStatus#RECEIVED state and stores
    // the deadline calculated from the SLA for the selected priority.
    public static Ticket receive(
            String id,
            String deviceName,
            String issueDescription,
            Priority priority,
            Instant receivedAt,
            RepairSla sla) {
        Objects.requireNonNull(sla, "sla must not be null");
        return new Ticket(
                id,
                deviceName,
                issueDescription,
                priority,
                TicketStatus.RECEIVED,
                receivedAt,
                sla.deadlineFor(priority, receivedAt),
                null,
                null);
    }

    // Applies the requested workflow transition.
    // The method only allows the next status in the sequence
    // RECEIVED -> IN_PROGRESS -> READY -> ISSUED. Skipped, repeated or reverse
    // transitions fail with InvalidTransitionException.
    public Ticket applyStatus(TicketStatus target, String technicianId, String resolution) {
        Objects.requireNonNull(target, "target status must not be null");
        return switch (target) {
            case RECEIVED -> throw invalidTransition(target);
            case IN_PROGRESS -> assignTechnician(technicianId);
            case READY -> completeRepair(resolution);
            case ISSUED -> issue();
        };
    }

    // Returns true only for open tickets whose deadline is strictly before
    // now. A ticket exactly at the deadline is not overdue yet.
    public boolean isOverdue(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        boolean open = status == TicketStatus.RECEIVED || status == TicketStatus.IN_PROGRESS;
        return open && now.isAfter(repairDeadline);
    }

    private Ticket assignTechnician(String newTechnicianId) {
        requireText(newTechnicianId, "technicianId");
        if (status != TicketStatus.RECEIVED) {
            throw invalidTransition(TicketStatus.IN_PROGRESS);
        }
        return new Ticket(
                id,
                deviceName,
                issueDescription,
                priority,
                TicketStatus.IN_PROGRESS,
                receivedAt,
                repairDeadline,
                newTechnicianId,
                null);
    }

    private Ticket completeRepair(String newResolution) {
        requireText(newResolution, "resolution");
        if (status != TicketStatus.IN_PROGRESS) {
            throw invalidTransition(TicketStatus.READY);
        }
        return new Ticket(
                id,
                deviceName,
                issueDescription,
                priority,
                TicketStatus.READY,
                receivedAt,
                repairDeadline,
                technicianId,
                newResolution);
    }

    private Ticket issue() {
        if (status != TicketStatus.READY) {
            throw invalidTransition(TicketStatus.ISSUED);
        }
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

    private InvalidTransitionException invalidTransition(TicketStatus target) {
        return new InvalidTransitionException(id, status, target);
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException(field + " must not be blank");
        }
    }
}
