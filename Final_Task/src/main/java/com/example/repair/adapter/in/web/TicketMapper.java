package com.example.repair.adapter.in.web;

import com.example.repair.domain.Ticket;
import org.springframework.stereotype.Component;

import java.util.List;

// Converts domain tickets into the shared HTTP response DTO.
@Component
public class TicketMapper {

    public TicketResponse toResponse(Ticket ticket) {
        return new TicketResponse(
                ticket.id(),
                ticket.deviceName(),
                ticket.issueDescription(),
                ticket.priority(),
                ticket.status(),
                ticket.receivedAt(),
                ticket.repairDeadline(),
                ticket.technicianId(),
                ticket.resolution());
    }

    public List<TicketResponse> toResponses(List<Ticket> tickets) {
        return tickets.stream()
                .map(this::toResponse)
                .toList();
    }
}
