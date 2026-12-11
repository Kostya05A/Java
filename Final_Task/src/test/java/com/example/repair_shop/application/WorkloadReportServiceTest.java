package com.example.repair_shop.application;

import com.example.repair_shop.domain.Priority;
import com.example.repair_shop.domain.RepairSla;
import com.example.repair_shop.domain.Ticket;
import com.example.repair_shop.domain.TicketStatus;
import com.example.repair_shop.infrastructure.persistence.InMemoryTicketRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class WorkloadReportServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final RepairSla SLA = new RepairSla(Duration.ofHours(48), Duration.ofHours(8));

    @Test
    void returnsAllStatusesWithZeroesForEmptyRepository() {
        InMemoryTicketRepository repository = new InMemoryTicketRepository();
        WorkloadReportService service = new WorkloadReportService(
                repository, Clock.fixed(NOW, ZoneOffset.UTC));

        WorkloadReport report = service.report();

        assertThat(report.byStatus())
                .containsEntry(TicketStatus.RECEIVED, 0L)
                .containsEntry(TicketStatus.IN_PROGRESS, 0L)
                .containsEntry(TicketStatus.READY, 0L)
                .containsEntry(TicketStatus.ISSUED, 0L);
        assertThat(report.overdueCount()).isZero();
    }

    @Test
    void countsStatusesAndOverdueTickets() {
        InMemoryTicketRepository repository = new InMemoryTicketRepository();
        WorkloadReportService service = new WorkloadReportService(
                repository, Clock.fixed(NOW, ZoneOffset.UTC));

        repository.save(Ticket.receive(
                "received", "Phone", "Issue", Priority.NORMAL, NOW, SLA));
        repository.save(Ticket.receive(
                        "in-progress", "Laptop", "Issue", Priority.NORMAL,
                        NOW.minus(Duration.ofHours(100)), SLA)
                .transitionTo(TicketStatus.IN_PROGRESS, "tech-1", null));
        repository.save(Ticket.receive(
                        "ready", "Tablet", "Issue", Priority.NORMAL,
                        NOW.minus(Duration.ofHours(100)), SLA)
                .transitionTo(TicketStatus.IN_PROGRESS, "tech-1", null)
                .transitionTo(TicketStatus.READY, null, "Fixed"));
        repository.save(Ticket.receive(
                        "issued", "Monitor", "Issue", Priority.NORMAL,
                        NOW.minus(Duration.ofHours(100)), SLA)
                .transitionTo(TicketStatus.IN_PROGRESS, "tech-1", null)
                .transitionTo(TicketStatus.READY, null, "Fixed")
                .transitionTo(TicketStatus.ISSUED, null, null));

        WorkloadReport report = service.report();

        assertThat(report.byStatus())
                .containsEntry(TicketStatus.RECEIVED, 1L)
                .containsEntry(TicketStatus.IN_PROGRESS, 1L)
                .containsEntry(TicketStatus.READY, 1L)
                .containsEntry(TicketStatus.ISSUED, 1L);
        assertThat(report.overdueCount()).isEqualTo(1);
    }
}
