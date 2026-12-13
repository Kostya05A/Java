package com.example.repair_desk.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.example.repair_desk.application.TicketNotFoundException;
import com.example.repair_desk.application.TicketService;
import com.example.repair_desk.domain.InvalidTransitionException;
import com.example.repair_desk.domain.Priority;
import com.example.repair_desk.domain.RepairSla;
import com.example.repair_desk.domain.Ticket;
import com.example.repair_desk.domain.TicketStatus;
import com.example.repair_desk.web.GlobalExceptionHandler;
import com.example.repair_desk.web.TicketController;
import com.example.repair_desk.web.TicketDtoMapper;

import java.time.Duration;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TicketControllerWebTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final RepairSla SLA = new RepairSla(Duration.ofHours(48), Duration.ofHours(8));

    private TicketService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(TicketService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders
                .standaloneSetup(new TicketController(service, new TicketDtoMapper()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void createsTicketAndReturnsLocation() throws Exception {
        when(service.createTicket("Phone", "Broken screen", null)).thenReturn(receivedTicket());

        mockMvc.perform(post("/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceName":"Phone","issueDescription":"Broken screen"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        org.hamcrest.Matchers.containsString("/tickets/t-1")))
                .andExpect(jsonPath("$.id").value("t-1"))
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.repairDeadline").value("2026-01-03T10:00:00Z"));
    }

    @Test
    void changesStatusSuccessfully() throws Exception {
        Ticket inProgress = receivedTicket().transitionTo(
                TicketStatus.IN_PROGRESS, "tech-1", null);
        when(service.changeStatus("t-1", TicketStatus.IN_PROGRESS, "tech-1", null))
                .thenReturn(inProgress);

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
    void returnsBadRequestForBlankRequiredField() throws Exception {
        mockMvc.perform(post("/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"deviceName":"   ","issueDescription":"Broken"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(service);
    }

    @Test
    void returnsBadRequestForUnknownStatus() throws Exception {
        mockMvc.perform(patch("/tickets/t-1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"BROKEN"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(service);
    }

    @Test
    void returnsNotFoundForUnknownTicket() throws Exception {
        when(service.getTicket("missing")).thenThrow(new TicketNotFoundException("missing"));

        mockMvc.perform(get("/tickets/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TICKET_NOT_FOUND"));
    }

    @Test
    void returnsConflictForInvalidTransition() throws Exception {
        when(service.changeStatus(eq("t-1"), eq(TicketStatus.READY), isNull(), eq("Fixed")))
                .thenThrow(new InvalidTransitionException("invalid transition"));

        mockMvc.perform(patch("/tickets/t-1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"READY","resolution":"Fixed"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
    }

    private Ticket receivedTicket() {
        return Ticket.receive("t-1", "Phone", "Broken screen", Priority.NORMAL, NOW, SLA);
    }
}
