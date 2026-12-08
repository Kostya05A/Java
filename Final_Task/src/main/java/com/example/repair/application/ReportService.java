package com.example.repair.application;

import com.example.repair.domain.Ticket;
import com.example.repair.domain.TicketRepository;
import com.example.repair.domain.TicketStatus;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

// Builds the workload report using the repository port and the injected clock.
public class ReportService {

    private final TicketRepository ticketRepository;
    private final Clock clock;

    public ReportService(TicketRepository ticketRepository, Clock clock) {
        this.ticketRepository = Objects.requireNonNull(ticketRepository, "ticketRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public WorkloadReport generate() {
        List<Ticket> tickets = ticketRepository.findAll();
        Instant now = clock.instant();

        // Group by status and then add zeroes for statuses that have no tickets.
        Map<TicketStatus, Long> byStatus = tickets.stream()
                .collect(Collectors.groupingBy(
                        Ticket::status,
                        () -> new EnumMap<>(TicketStatus.class),
                        Collectors.counting()));
        for (TicketStatus status : TicketStatus.values()) {
            byStatus.putIfAbsent(status, 0L);
        }

        // Overdue rules live on the domain ticket, including the open-status filter.
        long overdueCount = tickets.stream()
                .filter(ticket -> ticket.isOverdue(now))
                .count();

        return new WorkloadReport(byStatus, overdueCount);
    }
}
