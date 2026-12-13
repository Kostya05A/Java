package com.example.repair_desk.summary;

import org.junit.jupiter.api.Test;

import com.example.repair_desk.application.Estimate;
import com.example.repair_desk.application.RepairEstimateProvider;
import com.example.repair_desk.application.TicketNotFoundException;
import com.example.repair_desk.application.TicketSummary;
import com.example.repair_desk.application.TicketSummaryService;
import com.example.repair_desk.domain.Priority;
import com.example.repair_desk.domain.RepairSla;
import com.example.repair_desk.domain.Ticket;
import com.example.repair_desk.domain.TicketStatus;
import com.example.repair_desk.infrastructure.persistence.InMemoryTicketRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TicketSummaryServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final RepairSla SLA = new RepairSla(Duration.ofHours(48), Duration.ofHours(8));

    @Test
    void returnsBothEstimatesOnSuccess() {
        InMemoryTicketRepository repository = new InMemoryTicketRepository();
        Ticket ticket = ticket(repository);
        FakeProvider provider = new FakeProvider(
                CompletableFuture.completedFuture(Estimate.available("In stock")),
                CompletableFuture.completedFuture(Estimate.available("1-2 days")));
        TicketSummaryService service = service(repository, provider, Duration.ofMillis(500));

        TicketSummary summary = service.summarize(ticket.id());

        assertThat(summary.ticketId()).isEqualTo(ticket.id());
        assertThat(summary.status()).isEqualTo(TicketStatus.RECEIVED);
        assertThat(summary.partsAvailability().value()).isEqualTo("In stock");
        assertThat(summary.deliveryEstimate().value()).isEqualTo("1-2 days");
    }

    @Test
    void preservesSuccessfulEstimateWhenOtherSourceFails() {
        InMemoryTicketRepository repository = new InMemoryTicketRepository();
        Ticket ticket = ticket(repository);
        FakeProvider provider = new FakeProvider(
                CompletableFuture.completedFuture(Estimate.available("In stock")),
                CompletableFuture.failedFuture(new IllegalStateException("delivery is down")));
        TicketSummaryService service = service(repository, provider, Duration.ofMillis(500));

        TicketSummary summary = service.summarize(ticket.id());

        assertThat(summary.partsAvailability().value()).isEqualTo("In stock");
        assertThat(summary.deliveryEstimate().successful()).isFalse();
        assertThat(summary.deliveryEstimate().error()).contains("delivery is down");
    }

    @Test
    void preservesSuccessfulEstimateWhenOtherSourceTimesOut() {
        InMemoryTicketRepository repository = new InMemoryTicketRepository();
        Ticket ticket = ticket(repository);
        FakeProvider provider = new FakeProvider(
                CompletableFuture.completedFuture(Estimate.available("In stock")),
                new CompletableFuture<>());
        TicketSummaryService service = service(repository, provider, Duration.ofMillis(100));

        TicketSummary summary = service.summarize(ticket.id());

        assertThat(summary.partsAvailability().value()).isEqualTo("In stock");
        assertThat(summary.deliveryEstimate().successful()).isFalse();
        assertThat(summary.deliveryEstimate().error()).isEqualTo("timeout");
    }

    @Test
    void failsForUnknownTicket() {
        InMemoryTicketRepository repository = new InMemoryTicketRepository();
        TicketSummaryService service = service(repository, new FakeProvider(
                CompletableFuture.completedFuture(Estimate.available("In stock")),
                CompletableFuture.completedFuture(Estimate.available("1 day"))), Duration.ofMillis(100));

        assertThatThrownBy(() -> service.summarize("missing"))
                .isInstanceOf(TicketNotFoundException.class);
    }

    private TicketSummaryService service(
            InMemoryTicketRepository repository,
            RepairEstimateProvider provider,
            Duration timeout) {
        return new TicketSummaryService(
                repository,
                provider,
                Clock.fixed(NOW, ZoneOffset.UTC),
                timeout);
    }

    private Ticket ticket(InMemoryTicketRepository repository) {
        Ticket ticket = Ticket.receive(
                "ticket-1", "Phone", "Broken screen", Priority.NORMAL, NOW, SLA);
        repository.save(ticket);
        return ticket;
    }

    private record FakeProvider(
            CompletableFuture<Estimate> parts,
            CompletableFuture<Estimate> delivery) implements RepairEstimateProvider {

        @Override
        public CompletableFuture<Estimate> partsAvailability(Ticket ticket, Duration timeout) {
            return parts;
        }

        @Override
        public CompletableFuture<Estimate> deliveryEstimate(Ticket ticket, Duration timeout) {
            return delivery;
        }
    }
}
