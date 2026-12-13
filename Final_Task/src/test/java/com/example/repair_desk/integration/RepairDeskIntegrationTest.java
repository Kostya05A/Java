package com.example.repair_desk.integration;

import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.example.repair_desk.domain.Technician;
import com.example.repair_desk.domain.TechnicianRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "repair.demo.enabled=false",
                "repair.stubs.enabled=false",
                "repair.sla.urgent=4h",
                "repair.report.directory=target/test-reports"
        })
@AutoConfigureTestRestTemplate
class RepairDeskIntegrationTest {

    private static final String TECHNICIAN_USERNAME = "technician";
    private static final String TECHNICIAN_PASSWORD = UUID.randomUUID().toString();

    @DynamicPropertySource
    static void securityProperties(DynamicPropertyRegistry registry) {
        registry.add("repair.security.technician-password", () -> TECHNICIAN_PASSWORD);
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private TechnicianRepository technicianRepository;

    @BeforeEach
    void seedTechnicians() {
        technicianRepository.save(new Technician("tech-1", "Anna"));
        technicianRepository.save(new Technician("tech-2", "Boris"));
    }

    @Test
    void usesOverriddenUrgentSlaForNewTicket() {
        ResponseEntity<Map> created = restTemplate.postForEntity(
                "/tickets",
                Map.of(
                        "deviceName", "Phone",
                        "issueDescription", "Broken screen",
                        "priority", "URGENT"),
                Map.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getHeaders().getLocation()).isNotNull();

        Map<?, ?> body = restTemplate.getForObject(created.getHeaders().getLocation(), Map.class);
        Instant receivedAt = Instant.parse((String) body.get("receivedAt"));
        Instant repairDeadline = Instant.parse((String) body.get("repairDeadline"));

        assertThat(Duration.between(receivedAt, repairDeadline)).isEqualTo(Duration.ofHours(4));

        ResponseEntity<Map> normal = restTemplate.postForEntity(
                "/tickets",
                Map.of("deviceName", "Tablet", "issueDescription", "Battery drains"),
                Map.class);
        Map<?, ?> normalBody = normal.getBody();
        assertThat(Duration.between(
                Instant.parse((String) normalBody.get("receivedAt")),
                Instant.parse((String) normalBody.get("repairDeadline"))))
                .isEqualTo(Duration.ofHours(48));
    }

    @Test
    void passesHttpRequestThroughControllerServiceAndRepository() {
        ResponseEntity<Map> created = restTemplate.postForEntity(
                "/tickets",
                Map.of("deviceName", "Laptop", "issueDescription", "Fan noise"),
                Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String id = (String) created.getBody().get("id");

        ResponseEntity<Map> inProgress = patchStatus(id, Map.of(
                "status", "IN_PROGRESS",
                "technicianId", "tech-1"));
        assertThat(inProgress.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(inProgress.getBody().get("status")).isEqualTo("IN_PROGRESS");

        ResponseEntity<Map> ready = patchStatus(id, Map.of(
                "status", "READY",
                "resolution", "Replaced fan"));
        assertThat(ready.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ready.getBody().get("resolution")).isEqualTo("Replaced fan");

        ResponseEntity<Map> issued = patchStatus(id, Map.of("status", "ISSUED"));
        assertThat(issued.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(issued.getBody().get("status")).isEqualTo("ISSUED");

        ResponseEntity<Map> loaded = restTemplate.getForEntity("/tickets/" + id, Map.class);
        assertThat(loaded.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(loaded.getBody().get("technicianId")).isEqualTo("tech-1");
        assertThat(loaded.getBody().get("status")).isEqualTo("ISSUED");
    }

    private ResponseEntity<Map> patchStatus(String id, Map<String, Object> body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBasicAuth(TECHNICIAN_USERNAME, TECHNICIAN_PASSWORD);
        return restTemplate.exchange(
                "/tickets/" + id + "/status",
                HttpMethod.PATCH,
                new HttpEntity<>(body, headers),
                Map.class);
    }
}
