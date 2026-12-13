package com.example.repair_desk.application;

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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class ConcurrentAssignmentTest {

    @Test
    void onlyOneConcurrentAssignmentSucceeds() throws Exception {
        InMemoryTicketRepository ticketRepository = new InMemoryTicketRepository();
        InMemoryTechnicianRepository technicianRepository = new InMemoryTechnicianRepository();
        technicianRepository.save(new Technician("tech-1", "Anna"));
        technicianRepository.save(new Technician("tech-2", "Boris"));
        RepairSla sla = new RepairSla(Duration.ofHours(48), Duration.ofHours(8));
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T10:00:00Z"), ZoneOffset.UTC);
        TicketService service = new TicketService(
                ticketRepository, technicianRepository, sla, clock);
        Ticket ticket = service.createTicket("Phone", "Broken screen", Priority.URGENT);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Ticket> first = executor.submit(assign(service, start, ticket.id(), "tech-1"));
            Future<Ticket> second = executor.submit(assign(service, start, ticket.id(), "tech-2"));
            start.countDown();

            List<Ticket> successful = new ArrayList<>();
            int conflicts = 0;
            for (Future<Ticket> future : List.of(first, second)) {
                try {
                    successful.add(future.get(5, TimeUnit.SECONDS));
                } catch (ExecutionException exception) {
                    assertThat(exception.getCause()).isInstanceOf(InvalidTransitionException.class);
                    conflicts++;
                }
            }

            assertThat(successful).hasSize(1);
            assertThat(conflicts).isEqualTo(1);

            Ticket stored = service.getTicket(ticket.id());
            assertThat(stored.status()).isEqualTo(TicketStatus.IN_PROGRESS);
            assertThat(stored.technicianId()).isEqualTo(successful.getFirst().technicianId());
        } finally {
            executor.shutdownNow();
        }
    }

    private static Callable<Ticket> assign(
            TicketService service,
            CountDownLatch start,
            String ticketId,
            String technicianId) {
        return () -> {
            start.await();
            return service.changeStatus(ticketId, TicketStatus.IN_PROGRESS, technicianId, null);
        };
    }
}
