package com.example.repair_shop.application;

import com.example.repair_shop.domain.Ticket;
import com.example.repair_shop.domain.TicketRepository;
import com.example.repair_shop.domain.TicketStatus;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public class WorkloadReportService {

    private final TicketRepository ticketRepository;
    private final Clock clock;

    public WorkloadReportService(TicketRepository ticketRepository, Clock clock) {
        this.ticketRepository = Objects.requireNonNull(ticketRepository, "ticketRepository");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public WorkloadReport report() {
        List<Ticket> tickets = ticketRepository.findAll();
        Instant now = clock.instant();

        Map<TicketStatus, Long> byStatus = tickets.stream()
                .collect(Collectors.groupingBy(
                        Ticket::status,
                        () -> new EnumMap<>(TicketStatus.class),
                        Collectors.counting()));
        for (TicketStatus status : TicketStatus.values()) {
            byStatus.putIfAbsent(status, 0L);
        }

        long overdueCount = tickets.stream()
                .filter(ticket -> ticket.isOverdue(now))
                .count();

        return new WorkloadReport(byStatus, overdueCount);
    }
}
