package com.example.repair_desk.web;

import org.springframework.stereotype.Component;

import com.example.repair_desk.domain.Ticket;
import com.example.repair_desk.web.dto.TicketResponse;

@Component
public class TicketDtoMapper {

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
}
