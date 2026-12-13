package com.example.repair_desk.web;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.example.repair_desk.application.TicketService;
import com.example.repair_desk.domain.Priority;
import com.example.repair_desk.domain.Ticket;
import com.example.repair_desk.domain.TicketStatus;
import com.example.repair_desk.web.dto.CreateTicketRequest;
import com.example.repair_desk.web.dto.TicketResponse;
import com.example.repair_desk.web.dto.UpdateStatusRequest;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final TicketDtoMapper mapper;

    public TicketController(TicketService ticketService, TicketDtoMapper mapper) {
        this.ticketService = ticketService;
        this.mapper = mapper;
    }

    @PostMapping
    public ResponseEntity<TicketResponse> create(@Valid @RequestBody CreateTicketRequest request) {
        Ticket ticket = ticketService.createTicket(
                request.deviceName(),
                request.issueDescription(),
                request.priority());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(ticket.id())
                .toUri();
        return ResponseEntity.created(location).body(mapper.toResponse(ticket));
    }

    @GetMapping("/{id}")
    public TicketResponse get(@PathVariable String id) {
        return mapper.toResponse(ticketService.getTicket(id));
    }

    @GetMapping
    public List<TicketResponse> list(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) Priority priority) {
        return ticketService.findTickets(status, priority).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @PatchMapping("/{id}/status")
    public TicketResponse changeStatus(
            @PathVariable String id,
            @Valid @RequestBody UpdateStatusRequest request) {
        Ticket ticket = ticketService.changeStatus(
                id,
                request.status(),
                request.technicianId(),
                request.resolution());
        return mapper.toResponse(ticket);
    }
}
