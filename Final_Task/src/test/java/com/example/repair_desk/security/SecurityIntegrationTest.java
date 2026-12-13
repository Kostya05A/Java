package com.example.repair_desk.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.example.repair_desk.application.TicketService;
import com.example.repair_desk.domain.Priority;
import com.example.repair_desk.domain.Technician;
import com.example.repair_desk.domain.TechnicianRepository;
import com.example.repair_desk.domain.Ticket;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "repair.demo.enabled=false",
        "repair.stubs.enabled=false",
        "repair.report.directory=target/test-reports"
})
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    private static final String TECHNICIAN_USERNAME = "technician";
    private static final String MANAGER_USERNAME = "manager";
    private static final String TECHNICIAN_PASSWORD = UUID.randomUUID().toString();
    private static final String MANAGER_PASSWORD = UUID.randomUUID().toString();

    @DynamicPropertySource
    static void securityProperties(DynamicPropertyRegistry registry) {
        registry.add("repair.security.technician-password", () -> TECHNICIAN_PASSWORD);
        registry.add("repair.security.manager-password", () -> MANAGER_PASSWORD);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TicketService ticketService;

    @Autowired
    private TechnicianRepository technicianRepository;

    @BeforeEach
    void seedTechnician() {
        technicianRepository.save(new Technician("tech-1", "Anna"));
    }

    @Test
    void anonymousCannotChangeStatus() throws Exception {
        mockMvc.perform(patch("/tickets/any/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS","technicianId":"tech-1"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void technicianCannotReadReport() throws Exception {
        mockMvc.perform(get("/reports/workload")
                        .with(httpBasic(TECHNICIAN_USERNAME, TECHNICIAN_PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void technicianCanChangeStatus() throws Exception {
        Ticket ticket = ticketService.createTicket("Phone", "Broken screen", Priority.NORMAL);

        mockMvc.perform(patch("/tickets/{id}/status", ticket.id())
                        .with(httpBasic(TECHNICIAN_USERNAME, TECHNICIAN_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS","technicianId":"tech-1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void managerCanReadReport() throws Exception {
        mockMvc.perform(get("/reports/workload")
                        .with(httpBasic(MANAGER_USERNAME, MANAGER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byStatus").exists());
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void browserInterfaceIsPublic() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<!doctype html>")));
    }
}
