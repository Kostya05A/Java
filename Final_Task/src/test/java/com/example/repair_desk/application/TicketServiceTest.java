package com.example.repair_desk.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.repair_desk.application.TicketService;
import com.example.repair_desk.domain.InvalidTransitionException;
import com.example.repair_desk.domain.Priority;
import com.example.repair_desk.domain.RepairSla;
import com.example.repair_desk.domain.Technician;
import com.example.repair_desk.domain.Ticket;
import com.example.repair_desk.domain.TicketStatus;
import com.example.repair_desk.infrastructure.persistence.InMemoryTechnicianRepository;
import com.example.repair_desk.infrastructure.persistence.InMemoryTicketRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TicketServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final RepairSla SLA = new RepairSla(Duration.ofHours(48), Duration.ofHours(8));

    private InMemoryTicketRepository ticketRepository;
    private InMemoryTechnicianRepository technicianRepository;
    private TicketService service;

    @BeforeEach
    void setUp() {
        ticketRepository = new InMemoryTicketRepository();
        technicianRepository = new InMemoryTechnicianRepository();
        technicianRepository.save(new Technician("tech-1", "Anna"));
        technicianRepository.save(new Technician("tech-2", "Boris"));
        service = new TicketService(ticketRepository, technicianRepository, SLA, CLOCK);
    }

    @Test
    void calculatesBothDeadlinesFromFixedClock() {
        Ticket normal = service.createTicket("Phone", "Broken screen", null);
        Ticket urgent = service.createTicket("Laptop", "No power", Priority.URGENT);

        assertThat(normal.priority()).isEqualTo(Priority.NORMAL);
        assertThat(normal.receivedAt()).isEqualTo(NOW);
        assertThat(normal.repairDeadline()).isEqualTo(NOW.plus(Duration.ofHours(48)));
        assertThat(urgent.priority()).isEqualTo(Priority.URGENT);
        assertThat(urgent.receivedAt()).isEqualTo(NOW);
        assertThat(urgent.repairDeadline()).isEqualTo(NOW.plus(Duration.ofHours(8)));
    }

    @Test
    void isOverdueOnlyStrictlyAfterDeadlineAndOnlyForActiveStatuses() {
        Ticket normal = service.createTicket("Phone", "Broken screen", null);

        assertThat(normal.isOverdue(NOW.plus(Duration.ofHours(48)))).isFalse();
        assertThat(normal.isOverdue(NOW.plus(Duration.ofHours(48)).minusNanos(1))).isFalse();
        assertThat(normal.isOverdue(NOW.plus(Duration.ofHours(48)).plusNanos(1))).isTrue();

        Ticket inProgress = service.changeStatus(
                normal.id(), TicketStatus.IN_PROGRESS, "tech-1", null);
        assertThat(inProgress.isOverdue(NOW.plus(Duration.ofHours(48)).plusNanos(1))).isTrue();

        Ticket ready = service.changeStatus(
                inProgress.id(), TicketStatus.READY, null, "Replaced screen");
        assertThat(ready.isOverdue(NOW.plus(Duration.ofHours(100)))).isFalse();
    }

    @Test
    void runsFullLifecycleAndPreservesHistory() {
        Ticket received = service.createTicket("Tablet", "Battery drains", Priority.NORMAL);

        Ticket inProgress = service.changeStatus(
                received.id(), TicketStatus.IN_PROGRESS, "tech-1", null);
        Ticket ready = service.changeStatus(
                inProgress.id(), TicketStatus.READY, null, "Replaced battery");
        Ticket issued = service.changeStatus(
                ready.id(), TicketStatus.ISSUED, null, null);

        assertThat(inProgress.status()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(inProgress.technicianId()).isEqualTo("tech-1");
        assertThat(ready.status()).isEqualTo(TicketStatus.READY);
        assertThat(ready.technicianId()).isEqualTo("tech-1");
        assertThat(ready.resolution()).isEqualTo("Replaced battery");
        assertThat(issued.status()).isEqualTo(TicketStatus.ISSUED);
        assertThat(service.getTicket(issued.id())).isEqualTo(issued);
    }

    @Test
    void rejectsSkippedAndRepeatedTransitions() {
        Ticket ticket = service.createTicket("Monitor", "Flickers", Priority.NORMAL);

        assertThatThrownBy(() -> service.changeStatus(
                ticket.id(), TicketStatus.READY, null, "Fixed"))
                .isInstanceOf(InvalidTransitionException.class);

        service.changeStatus(ticket.id(), TicketStatus.IN_PROGRESS, "tech-1", null);

        assertThatThrownBy(() -> service.changeStatus(
                ticket.id(), TicketStatus.IN_PROGRESS, "tech-2", null))
                .isInstanceOf(InvalidTransitionException.class);
    }

    @Test
    void combinesFiltersAndSortsUrgentThenReceivedTimeThenId() {
        ticketRepository.save(Ticket.receive("b", "Phone", "Issue", Priority.NORMAL, NOW, SLA));
        ticketRepository.save(Ticket.receive(
                "a", "Laptop", "Issue", Priority.NORMAL, NOW, SLA));
        ticketRepository.save(Ticket.receive(
                "c", "Tablet", "Issue", Priority.URGENT, NOW.plus(Duration.ofHours(1)), SLA));

        List<Ticket> all = service.findTickets(null, null);
        assertThat(all).extracting(Ticket::id).containsExactly("c", "a", "b");

        List<Ticket> receivedUrgent = service.findTickets(TicketStatus.RECEIVED, Priority.URGENT);
        assertThat(receivedUrgent).extracting(Ticket::id).containsExactly("c");

        List<Ticket> receivedNormal = service.findTickets(TicketStatus.RECEIVED, Priority.NORMAL);
        assertThat(receivedNormal).extracting(Ticket::id).containsExactly("a", "b");
    }
}
