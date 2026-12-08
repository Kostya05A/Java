package com.example.repair.integration;

import com.example.repair.adapter.in.web.TicketResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "repair.demo-data.enabled=false",
                "repair.sla.urgent=4h"
        })
@AutoConfigureTestRestTemplate
class SlaOverrideIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void newUrgentTicketUsesOverriddenUrgentSla() {
        TicketResponse urgent = createTicket("Laptop", "No power", "URGENT");

        assertThat(Duration.between(urgent.receivedAt(), urgent.repairDeadline()))
                .isEqualTo(Duration.ofHours(4));
    }

    @Test
    void newNormalTicketKeepsNormalSla() {
        TicketResponse normal = createTicket("Laptop", "No power", null);

        assertThat(Duration.between(normal.receivedAt(), normal.repairDeadline()))
                .isEqualTo(Duration.ofHours(48));
    }

    private TicketResponse createTicket(String deviceName, String issueDescription, String priority) {
        Map<String, String> body = priority == null
                ? Map.of("deviceName", deviceName, "issueDescription", issueDescription)
                : Map.of("deviceName", deviceName, "issueDescription", issueDescription, "priority", priority);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<TicketResponse> response = restTemplate.postForEntity(
                "/tickets", new HttpEntity<>(body, headers), TicketResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        return response.getBody();
    }
}
