package com.example.repair.application;

import com.example.repair.adapter.out.memory.InMemoryTechnicianRepository;
import com.example.repair.adapter.out.memory.InMemoryTicketRepository;
import com.example.repair.domain.InvalidRequestException;
import com.example.repair.domain.InvalidTransitionException;
import com.example.repair.domain.Priority;
import com.example.repair.domain.RepairSla;
import com.example.repair.domain.Technician;
import com.example.repair.domain.Ticket;
import com.example.repair.domain.TicketStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TicketServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final RepairSla SLA = new RepairSla(Duration.ofHours(48), Duration.ofHours(8));

    private InMemoryTicketRepository ticketRepository;
    private InMemoryTechnicianRepository technicianRepository;
    private TicketService service;

    @BeforeEach
    void setUp() {
        ticketRepository = new InMemoryTicketRepository();
        technicianRepository = new InMemoryTechnicianRepository();
        technicianRepository.save(new Technician("tech-1", "Alice"));
        technicianRepository.save(new Technician("tech-2", "Bob"));
        service = new TicketService(ticketRepository, technicianRepository, SLA, CLOCK);
    }

    @Test
    void createsNormalTicketByDefaultWithNormalDeadline() {
        Ticket ticket = service.create("Laptop", "Does not boot", null);

        assertThat(ticket.id()).isNotBlank();
        assertThat(ticket.deviceName()).isEqualTo("Laptop");
        assertThat(ticket.issueDescription()).isEqualTo("Does not boot");
        assertThat(ticket.priority()).isEqualTo(Priority.NORMAL);
        assertThat(ticket.status()).isEqualTo(TicketStatus.RECEIVED);
        assertThat(ticket.receivedAt()).isEqualTo(NOW);
        assertThat(ticket.repairDeadline()).isEqualTo(NOW.plus(Duration.ofHours(48)));
        assertThat(ticket.technicianId()).isNull();
        assertThat(ticket.resolution()).isNull();
    }

    @Test
    void createsUrgentTicketWithUrgentDeadline() {
        Ticket ticket = service.create("Laptop", "Does not boot", Priority.URGENT);

        assertThat(ticket.priority()).isEqualTo(Priority.URGENT);
        assertThat(ticket.repairDeadline()).isEqualTo(NOW.plus(Duration.ofHours(8)));
    }

    @Test
    void overdueIsFalseExactlyAtDeadlineAndTrueStrictlyAfter() {
        Ticket ticket = service.create("Laptop", "Does not boot", Priority.URGENT);
        Instant deadline = ticket.repairDeadline();

        assertThat(ticket.isOverdue(deadline.minusNanos(1))).isFalse();
        assertThat(ticket.isOverdue(deadline)).isFalse();
        assertThat(ticket.isOverdue(deadline.plusNanos(1))).isTrue();
    }

    @Test
    void finishedTicketsAreNotOverdue() {
        Ticket ticket = service.create("Phone", "Broken screen", Priority.URGENT);
        service.changeStatus(ticket.id(), TicketStatus.IN_PROGRESS, "tech-1", null);
        Ticket ready = service.changeStatus(ticket.id(), TicketStatus.READY, null, "Replaced screen");

        assertThat(ready.isOverdue(NOW.plus(Duration.ofDays(10)))).isFalse();
    }

    @Test
    void runsFullLifecycleAndKeepsHistory() {
        Ticket created = service.create("Phone", "Broken screen", Priority.NORMAL);

        Ticket assigned = service.changeStatus(created.id(), TicketStatus.IN_PROGRESS, "tech-1", null);
        assertThat(assigned.status()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(assigned.technicianId()).isEqualTo("tech-1");

        Ticket ready = service.changeStatus(created.id(), TicketStatus.READY, null, "Screen replaced");
        assertThat(ready.status()).isEqualTo(TicketStatus.READY);
        assertThat(ready.technicianId()).isEqualTo("tech-1");
        assertThat(ready.resolution()).isEqualTo("Screen replaced");

        Ticket issued = service.changeStatus(created.id(), TicketStatus.ISSUED, null, null);
        assertThat(issued.status()).isEqualTo(TicketStatus.ISSUED);
        assertThat(service.get(created.id())).isEqualTo(issued);
    }

    @Test
    void rejectsSkippedTransition() {
        Ticket ticket = service.create("Phone", "Broken screen", Priority.NORMAL);

        assertThatThrownBy(() -> service.changeStatus(ticket.id(), TicketStatus.READY, null, "Done"))
                .isInstanceOf(InvalidTransitionException.class);
    }

    @Test
    void rejectsRepeatedTransition() {
        Ticket ticket = service.create("Phone", "Broken screen", Priority.NORMAL);
        service.changeStatus(ticket.id(), TicketStatus.IN_PROGRESS, "tech-1", null);

        assertThatThrownBy(() ->
                service.changeStatus(ticket.id(), TicketStatus.IN_PROGRESS, "tech-2", null))
                .isInstanceOf(InvalidTransitionException.class);
    }

    @Test
    void rejectsBlankRequiredFields() {
        assertThatThrownBy(() -> service.create("  ", "Broken screen", Priority.NORMAL))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void combinesFiltersAndSortsByPriorityThenTimeThenId() {
        ticketRepository.save(Ticket.receive(
                "u-late", "Device", "Issue", Priority.URGENT, NOW.plusSeconds(20), SLA));
        ticketRepository.save(Ticket.receive(
                "u-b", "Device", "Issue", Priority.URGENT, NOW.plusSeconds(10), SLA));
        ticketRepository.save(Ticket.receive(
                "u-a", "Device", "Issue", Priority.URGENT, NOW.plusSeconds(10), SLA));
        ticketRepository.save(Ticket.receive(
                "n-early", "Device", "Issue", Priority.NORMAL, NOW.plusSeconds(5), SLA));
        ticketRepository.save(Ticket.receive(
                "n-late", "Device", "Issue", Priority.NORMAL, NOW.plusSeconds(30), SLA));

        List<String> allIds = service.find(null, null).stream().map(Ticket::id).toList();
        assertThat(allIds).containsExactly("u-a", "u-b", "u-late", "n-early", "n-late");

        List<String> urgentReceived = service.find(TicketStatus.RECEIVED, Priority.URGENT)
                .stream()
                .map(Ticket::id)
                .toList();
        assertThat(urgentReceived).containsExactly("u-a", "u-b", "u-late");

        assertThat(service.find(TicketStatus.READY, null)).isEmpty();
    }

    @Test
    void reportsZerosForEmptyRepository() {
        WorkloadReport report = new ReportService(ticketRepository, CLOCK).generate();

        assertThat(report.byStatus())
                .containsEntry(TicketStatus.RECEIVED, 0L)
                .containsEntry(TicketStatus.IN_PROGRESS, 0L)
                .containsEntry(TicketStatus.READY, 0L)
                .containsEntry(TicketStatus.ISSUED, 0L);
        assertThat(report.overdueCount()).isZero();
    }

    @Test
    void reportsCountsAndOverdueOpenTicketsOnly() {
        Ticket overdueReceived = Ticket.receive(
                "received-overdue", "Device", "Issue", Priority.URGENT,
                NOW.minus(Duration.ofHours(10)), SLA);
        Ticket overdueInProgress = Ticket.receive(
                        "in-progress-overdue", "Device", "Issue", Priority.URGENT,
                        NOW.minus(Duration.ofHours(10)), SLA)
                .applyStatus(TicketStatus.IN_PROGRESS, "tech-1", null);
        Ticket readyAfterDeadline = Ticket.receive(
                        "ready", "Device", "Issue", Priority.URGENT,
                        NOW.minus(Duration.ofHours(10)), SLA)
                .applyStatus(TicketStatus.IN_PROGRESS, "tech-1", null)
                .applyStatus(TicketStatus.READY, null, "Fixed");
        Ticket issued = Ticket.receive(
                        "issued", "Device", "Issue", Priority.URGENT,
                        NOW.minus(Duration.ofHours(10)), SLA)
                .applyStatus(TicketStatus.IN_PROGRESS, "tech-1", null)
                .applyStatus(TicketStatus.READY, null, "Fixed")
                .applyStatus(TicketStatus.ISSUED, null, null);

        ticketRepository.save(overdueReceived);
        ticketRepository.save(overdueInProgress);
        ticketRepository.save(readyAfterDeadline);
        ticketRepository.save(issued);

        WorkloadReport report = new ReportService(ticketRepository, CLOCK).generate();

        assertThat(report.byStatus())
                .containsEntry(TicketStatus.RECEIVED, 1L)
                .containsEntry(TicketStatus.IN_PROGRESS, 1L)
                .containsEntry(TicketStatus.READY, 1L)
                .containsEntry(TicketStatus.ISSUED, 1L);
        assertThat(report.overdueCount()).isEqualTo(2L);
    }
}
