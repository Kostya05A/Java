package com.example.repair.adapter.in.web;

import com.example.repair.application.TicketService;
import com.example.repair.domain.InvalidTransitionException;
import com.example.repair.domain.Priority;
import com.example.repair.domain.RepairSla;
import com.example.repair.domain.Ticket;
import com.example.repair.domain.TicketNotFoundException;
import com.example.repair.domain.TicketStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TicketController.class)
@Import({TicketMapper.class, ApiExceptionHandler.class})
class TicketControllerWebTest {

    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");
    private static final RepairSla SLA = new RepairSla(Duration.ofHours(48), Duration.ofHours(8));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TicketService ticketService;

    @Test
    void createReturnsCreatedWithLocationAndBody() throws Exception {
        Ticket ticket = Ticket.receive("t-1", "Laptop", "No power", Priority.NORMAL, NOW, SLA);
        when(ticketService.create("Laptop", "No power", null)).thenReturn(ticket);

        mockMvc.perform(post("/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceName":"Laptop","issueDescription":"No power"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.endsWith("/tickets/t-1")))
                .andExpect(jsonPath("$.id").value("t-1"))
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.repairDeadline").value("2026-01-17T10:00:00Z"));
    }

    @Test
    void statusChangeReturnsUpdatedTicket() throws Exception {
        Ticket ticket = Ticket.receive("t-1", "Laptop", "No power", Priority.NORMAL, NOW, SLA)
                .applyStatus(TicketStatus.IN_PROGRESS, "tech-1", null);
        when(ticketService.changeStatus("t-1", TicketStatus.IN_PROGRESS, "tech-1", null))
                .thenReturn(ticket);

        mockMvc.perform(patch("/tickets/t-1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS","technicianId":"tech-1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.technicianId").value("tech-1"));
    }

    @Test
    void blankDeviceNameReturnsInvalidRequest() throws Exception {
        mockMvc.perform(post("/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceName":"   ","issueDescription":"No power"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verify(ticketService, never()).create(any(), any(), any());
    }

    @Test
    void missingTechnicianReturnsInvalidRequestBeforeServiceCall() throws Exception {
        mockMvc.perform(patch("/tickets/t-1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verify(ticketService, never()).changeStatus(any(), any(), any(), any());
    }

    @Test
    void unknownStatusValueReturnsInvalidRequest() throws Exception {
        mockMvc.perform(patch("/tickets/t-1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"UNKNOWN"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void unknownTicketReturnsNotFound() throws Exception {
        when(ticketService.get("missing")).thenThrow(new TicketNotFoundException("missing"));

        mockMvc.perform(get("/tickets/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TICKET_NOT_FOUND"));
    }

    @Test
    void invalidTransitionReturnsConflict() throws Exception {
        when(ticketService.changeStatus("t-1", TicketStatus.READY, null, "Done"))
                .thenThrow(new InvalidTransitionException("t-1", TicketStatus.RECEIVED, TicketStatus.READY));

        mockMvc.perform(patch("/tickets/t-1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"READY","resolution":"Done"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
    }

    @Test
    void invalidPriorityReturnsInvalidRequest() throws Exception {
        mockMvc.perform(post("/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceName":"Laptop","issueDescription":"No power","priority":"LOW"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verify(ticketService, never()).create(any(), any(), isNull());
    }
}
