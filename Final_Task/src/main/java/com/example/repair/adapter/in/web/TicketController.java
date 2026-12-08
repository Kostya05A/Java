package com.example.repair.adapter.in.web;

import com.example.repair.application.TicketRequestRules;
import com.example.repair.application.TicketService;
import com.example.repair.domain.Priority;
import com.example.repair.domain.Ticket;
import com.example.repair.domain.TicketStatus;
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

import java.net.URI;
import java.util.List;

// HTTP adapter for ticket commands and queries.
@RestController
@RequestMapping("/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final TicketMapper ticketMapper;

    public TicketController(TicketService ticketService, TicketMapper ticketMapper) {
        this.ticketService = ticketService;
        this.ticketMapper = ticketMapper;
    }

    // Returns the created ticket together with a Location header for reading it.
    @PostMapping
    public ResponseEntity<TicketResponse> create(@Valid @RequestBody CreateTicketRequest request) {
        Ticket ticket = ticketService.create(
                request.deviceName(),
                request.issueDescription(),
                request.priority());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(ticket.id())
                .toUri();
        return ResponseEntity.created(location).body(ticketMapper.toResponse(ticket));
    }

    @GetMapping("/{id}")
    public TicketResponse get(@PathVariable String id) {
        return ticketMapper.toResponse(ticketService.get(id));
    }

    @GetMapping
    public List<TicketResponse> findAll(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) Priority priority) {
        return ticketMapper.toResponses(ticketService.find(status, priority));
    }

    // Conditional payload validation runs before the service and before any
    // ticket lookup, as required by the HTTP contract.
    @PatchMapping("/{id}/status")
    public TicketResponse changeStatus(
            @PathVariable String id,
            @Valid @RequestBody ChangeStatusRequest request) {
        TicketRequestRules.validateStatusChange(
                request.status(),
                request.technicianId(),
                request.resolution());
        Ticket ticket = ticketService.changeStatus(
                id,
                request.status(),
                request.technicianId(),
                request.resolution());
        return ticketMapper.toResponse(ticket);
    }
}
