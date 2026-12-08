package com.example.repair.integration;

import com.example.repair.adapter.in.web.TicketResponse;
import com.example.repair.domain.Priority;
import com.example.repair.domain.TicketStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class RepairApplicationIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void fullHttpFlowPassesThroughControllerServiceAndRepository() {
        ResponseEntity<TicketResponse> created = restTemplate.postForEntity(
                "/tickets",
                json(Map.of("deviceName", "Laptop", "issueDescription", "No power", "priority", "URGENT")),
                TicketResponse.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getHeaders().getLocation()).isNotNull();
        TicketResponse ticket = created.getBody();
        assertThat(ticket).isNotNull();
        assertThat(ticket.status()).isEqualTo(TicketStatus.RECEIVED);
        assertThat(ticket.priority()).isEqualTo(Priority.URGENT);

        ResponseEntity<TicketResponse> fetched = restTemplate.getForEntity(
                "/tickets/" + ticket.id(), TicketResponse.class);
        assertThat(fetched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(fetched.getBody()).isEqualTo(ticket);

        ResponseEntity<TicketResponse> assigned = patch(
                "/tickets/" + ticket.id() + "/status",
                Map.of("status", "IN_PROGRESS", "technicianId", "tech-1"));
        assertThat(assigned.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(assigned.getBody()).isNotNull();
        assertThat(assigned.getBody().status()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(assigned.getBody().technicianId()).isEqualTo("tech-1");

        ResponseEntity<TicketResponse> ready = patch(
                "/tickets/" + ticket.id() + "/status",
                Map.of("status", "READY", "resolution", "Power connector replaced"));
        assertThat(ready.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ready.getBody()).isNotNull();
        assertThat(ready.getBody().status()).isEqualTo(TicketStatus.READY);
        assertThat(ready.getBody().resolution()).isEqualTo("Power connector replaced");

        ResponseEntity<TicketResponse> issued = patch(
                "/tickets/" + ticket.id() + "/status",
                Map.of("status", "ISSUED"));
        assertThat(issued.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(issued.getBody()).isNotNull();
        assertThat(issued.getBody().status()).isEqualTo(TicketStatus.ISSUED);
    }

    @Test
    void unknownTicketReturnsProblemDetailsCode() {
        ResponseEntity<String> response = restTemplate.getForEntity(
                "/tickets/does-not-exist", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).contains("\"code\":\"TICKET_NOT_FOUND\"");
    }

    private ResponseEntity<TicketResponse> patch(String url, Map<String, String> body) {
        return restTemplate.exchange(
                url,
                HttpMethod.PATCH,
                json(body),
                TicketResponse.class);
    }

    private static <T> HttpEntity<T> json(T body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }
}
