package com.example.repair_shop.application;

import com.example.repair_shop.domain.InvalidTransitionException;
import com.example.repair_shop.domain.Priority;
import com.example.repair_shop.domain.RepairSla;
import com.example.repair_shop.domain.TechnicianRepository;
import com.example.repair_shop.domain.Ticket;
import com.example.repair_shop.domain.TicketRepository;
import com.example.repair_shop.domain.TicketStatus;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class TicketService {

    private final TicketRepository ticketRepository;
    private final TechnicianRepository technicianRepository;
    private final RepairSla repairSla;
    private final Clock clock;

    public TicketService(
            TicketRepository ticketRepository,
            TechnicianRepository technicianRepository,
            RepairSla repairSla,
            Clock clock) {
        this.ticketRepository = Objects.requireNonNull(ticketRepository, "ticketRepository");
        this.technicianRepository = Objects.requireNonNull(technicianRepository, "technicianRepository");
        this.repairSla = Objects.requireNonNull(repairSla, "repairSla");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Ticket createTicket(String deviceName, String issueDescription, Priority priority) {
        if (deviceName == null || deviceName.isBlank()) {
            throw new InvalidRequestException("Device name is required");
        }
        if (issueDescription == null || issueDescription.isBlank()) {
            throw new InvalidRequestException("Issue description is required");
        }
        Instant receivedAt = clock.instant();
        Ticket ticket = Ticket.receive(
                UUID.randomUUID().toString(),
                deviceName,
                issueDescription,
                priority == null ? Priority.NORMAL : priority,
                receivedAt,
                repairSla);
        ticketRepository.save(ticket);
        return ticket;
    }

    public Ticket getTicket(String id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new TicketNotFoundException(id));
    }

    public List<Ticket> findTickets(TicketStatus status, Priority priority) {
        return ticketRepository.findAll().stream()
                .filter(ticket -> status == null || ticket.status() == status)
                .filter(ticket -> priority == null || ticket.priority() == priority)
                .sorted(Comparator
                        .comparingInt((Ticket ticket) -> ticket.priority() == Priority.URGENT ? 0 : 1)
                        .thenComparing(Ticket::receivedAt)
                        .thenComparing(Ticket::id))
                .toList();
    }

    public Ticket changeStatus(
            String ticketId,
            TicketStatus targetStatus,
            String technicianId,
            String resolution) {
        validateStatusRequest(targetStatus, technicianId, resolution);

        Ticket current = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new TicketNotFoundException(ticketId));
        Ticket updated = current.transitionTo(targetStatus, technicianId, resolution);

        if (targetStatus == TicketStatus.IN_PROGRESS && !technicianRepository.existsById(technicianId)) {
            throw new TechnicianNotFoundException(technicianId);
        }

        if (!ticketRepository.replaceIfStatus(ticketId, current.status(), updated)) {
            throw new InvalidTransitionException(
                    "Ticket " + ticketId + " was changed concurrently");
        }
        return updated;
    }

    private void validateStatusRequest(
            TicketStatus targetStatus,
            String technicianId,
            String resolution) {
        Objects.requireNonNull(targetStatus, "Target status is required");
        if (targetStatus == TicketStatus.IN_PROGRESS
                && (technicianId == null || technicianId.isBlank())) {
            throw new InvalidRequestException("Technician id is required for IN_PROGRESS");
        }
        if (targetStatus == TicketStatus.READY
                && (resolution == null || resolution.isBlank())) {
            throw new InvalidRequestException("Resolution is required for READY");
        }
    }
}
