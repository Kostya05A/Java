package com.example.repair.application;

import com.example.repair.domain.InvalidTransitionException;
import com.example.repair.domain.Priority;
import com.example.repair.domain.RepairSla;
import com.example.repair.domain.TechnicianNotFoundException;
import com.example.repair.domain.Ticket;
import com.example.repair.domain.TicketNotFoundException;
import com.example.repair.domain.TicketRepository;
import com.example.repair.domain.TicketStatus;
import com.example.repair.domain.TechnicianRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

// Application service for creating, querying and moving repair tickets.
// The class has no Spring annotations and depends only on domain ports, so
// it can be tested with plain fake repositories.
public class TicketService {

    // URGENT tickets come first, then the oldest receipt time, then the id.
    private static final Comparator<Ticket> QUEUE_ORDER = Comparator
            .comparingInt((Ticket ticket) -> ticket.priority() == Priority.URGENT ? 0 : 1)
            .thenComparing(Ticket::receivedAt)
            .thenComparing(Ticket::id);

    private final TicketRepository ticketRepository;
    private final TechnicianRepository technicianRepository;
    private final RepairSla repairSla;
    private final Clock clock;

    public TicketService(
            TicketRepository ticketRepository,
            TechnicianRepository technicianRepository,
            RepairSla repairSla,
            Clock clock) {
        this.ticketRepository = Objects.requireNonNull(ticketRepository, "ticketRepository must not be null");
        this.technicianRepository = Objects.requireNonNull(technicianRepository, "technicianRepository must not be null");
        this.repairSla = Objects.requireNonNull(repairSla, "repairSla must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    // Accepts a device for repair and stores the deadline calculated from the
    // configured SLA.
    public Ticket create(String deviceName, String issueDescription, Priority priority) {
        TicketRequestRules.validateCreate(deviceName, issueDescription);
        Priority effectivePriority = priority == null ? Priority.NORMAL : priority;
        Instant receivedAt = clock.instant();
        Ticket ticket = Ticket.receive(
                UUID.randomUUID().toString(),
                deviceName,
                issueDescription,
                effectivePriority,
                receivedAt,
                repairSla);
        ticketRepository.save(ticket);
        return ticket;
    }

    public Ticket get(String id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new TicketNotFoundException(id));
    }

    // Returns tickets filtered by optional status and priority, in queue order.
    public List<Ticket> find(TicketStatus status, Priority priority) {
        return ticketRepository.findAll().stream()
                .filter(ticket -> status == null || ticket.status() == status)
                .filter(ticket -> priority == null || ticket.priority() == priority)
                .sorted(QUEUE_ORDER)
                .toList();
    }

    // Moves a ticket to the requested status.
    // Validation order is intentional: request payload first, then ticket
    // existence and transition legality, then technician existence. The final
    // compare-and-set prevents two concurrent assignments from both winning.
    public Ticket changeStatus(String id, TicketStatus target, String technicianId, String resolution) {
        TicketRequestRules.validateStatusChange(target, technicianId, resolution);

        Ticket current = get(id);
        Ticket updated = current.applyStatus(target, technicianId, resolution);

        if (target == TicketStatus.IN_PROGRESS) {
            technicianRepository.findById(technicianId)
                    .orElseThrow(() -> new TechnicianNotFoundException(technicianId));
        }

        // If another request changed the ticket first, the CAS fails and this
        // request loses the race with a conflict response.
        if (!ticketRepository.replace(id, current, updated)) {
            throw new InvalidTransitionException(id, current.status(), target);
        }
        return updated;
    }
}
