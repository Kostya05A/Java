package com.example.repair_shop.summary;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "repair.demo.enabled=false",
                "repair.report.directory=target/test-reports"
        })
@AutoConfigureTestRestTemplate
class TicketSummaryIntegrationTest {

    private static final int PARTS_PORT = freePort();
    private static final int DELIVERY_PORT = freePort();

    @DynamicPropertySource
    static void summaryProperties(DynamicPropertyRegistry registry) {
        registry.add("repair.stubs.enabled", () -> true);
        registry.add("repair.stubs.parts-port", () -> PARTS_PORT);
        registry.add("repair.stubs.delivery-port", () -> DELIVERY_PORT);
        registry.add("repair.summary.parts-url",
                () -> "http://localhost:" + PARTS_PORT + "/parts");
        registry.add("repair.summary.delivery-url",
                () -> "http://localhost:" + DELIVERY_PORT + "/delivery");
        registry.add("repair.summary.timeout", () -> "2s");
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void summaryCallsBothLocalEstimateStubsInParallel() {
        ResponseEntity<Map> created = restTemplate.postForEntity(
                "/tickets",
                Map.of(
                        "deviceName", "Smartphone",
                        "issueDescription", "Does not charge",
                        "priority", "URGENT"),
                Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String id = (String) created.getBody().get("id");

        ResponseEntity<Map> response = restTemplate.getForEntity(
                "/tickets/" + id + "/summary", Map.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<?, ?> body = response.getBody();
        assertThat(body.get("ticketId")).isEqualTo(id);
        assertThat(body.get("status")).isEqualTo("RECEIVED");

        Map<?, ?> parts = (Map<?, ?>) body.get("partsAvailability");
        Map<?, ?> delivery = (Map<?, ?>) body.get("deliveryEstimate");
        assertThat(parts.get("error")).isNull();
        assertThat((String) parts.get("value")).contains("in stock");
        assertThat(delivery.get("error")).isNull();
        assertThat((String) delivery.get("value")).contains("1-2 days");
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot allocate a free port", exception);
        }
    }
}
