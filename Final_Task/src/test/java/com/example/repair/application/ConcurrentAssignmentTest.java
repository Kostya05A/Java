package com.example.repair.application;

import com.example.repair.adapter.out.memory.InMemoryTechnicianRepository;
import com.example.repair.adapter.out.memory.InMemoryTicketRepository;
import com.example.repair.domain.InvalidTransitionException;
import com.example.repair.domain.Priority;
import com.example.repair.domain.RepairSla;
import com.example.repair.domain.Technician;
import com.example.repair.domain.Ticket;
import com.example.repair.domain.TicketStatus;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ConcurrentAssignmentTest {

    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    // Both threads wait on the same latch so their assignment calls start as
    // close to each other as possible.
    @Test
    void exactlyOneConcurrentAssignmentWins() throws Exception {
        InMemoryTicketRepository ticketRepository = new InMemoryTicketRepository();
        InMemoryTechnicianRepository technicianRepository = new InMemoryTechnicianRepository();
        technicianRepository.save(new Technician("tech-1", "Alice"));
        technicianRepository.save(new Technician("tech-2", "Bob"));
        RepairSla sla = new RepairSla(Duration.ofHours(48), Duration.ofHours(8));
        TicketService service = new TicketService(
                ticketRepository,
                technicianRepository,
                sla,
                Clock.fixed(NOW, ZoneOffset.UTC));

        Ticket ticket = service.create("Laptop", "Does not boot", Priority.URGENT);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        AtomicReference<String> winningTechnician = new AtomicReference<>();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> futures = List.of(
                    executor.submit(() -> assign(
                            service, ticket.id(), "tech-1", ready, start, successes, conflicts, winningTechnician)),
                    executor.submit(() -> assign(
                            service, ticket.id(), "tech-2", ready, start, successes, conflicts, winningTechnician)));

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(successes).hasValue(1);
        assertThat(conflicts).hasValue(1);

        // The stored ticket must contain the technician from the winning request.
        Ticket stored = ticketRepository.findById(ticket.id()).orElseThrow();
        assertThat(stored.status()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(stored.technicianId()).isEqualTo(winningTechnician.get());
    }

    private static void assign(
            TicketService service,
            String ticketId,
            String technicianId,
            CountDownLatch ready,
            CountDownLatch start,
            AtomicInteger successes,
            AtomicInteger conflicts,
            AtomicReference<String> winningTechnician) {
        ready.countDown();
        try {
            start.await(5, TimeUnit.SECONDS);
            service.changeStatus(ticketId, TicketStatus.IN_PROGRESS, technicianId, null);
            winningTechnician.set(technicianId);
            successes.incrementAndGet();
        } catch (InvalidTransitionException exception) {
            conflicts.incrementAndGet();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }
}
