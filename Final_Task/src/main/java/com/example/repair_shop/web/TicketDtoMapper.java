package com.example.repair_shop.web;

import com.example.repair_shop.domain.Ticket;
import com.example.repair_shop.web.dto.TicketResponse;
import org.springframework.stereotype.Component;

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
