package com.example.repair.integration;

import com.example.repair.adapter.in.web.ExportReportResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "repair.demo-data.enabled=false",
                "repair.report.directory=target/test-report-export"
        })
@AutoConfigureTestRestTemplate
class WorkloadReportExportIntegrationTest {

    private static final Path REPORT_DIRECTORY = Path.of("target/test-report-export");

    @Autowired
    private TestRestTemplate restTemplate;

    @BeforeEach
    @AfterEach
    void cleanReportDirectory() throws IOException {
        if (!Files.exists(REPORT_DIRECTORY)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(REPORT_DIRECTORY)) {
            paths.sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException exception) {
                            throw new IllegalStateException(exception);
                        }
                    });
        }
    }

    @Test
    void exportsWorkloadReportFileThroughHttpEndpoint() throws IOException {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        restTemplate.postForEntity(
                "/tickets",
                new HttpEntity<>(Map.of("deviceName", "Laptop", "issueDescription", "No power"), headers),
                String.class);

        ResponseEntity<ExportReportResponse> response = restTemplate.postForEntity(
                "/reports/workload/export", null, ExportReportResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        Path file = Path.of(response.getBody().file());
        assertThat(file).exists();
        assertThat(Files.readString(file))
                .contains("status,count")
                .contains("RECEIVED,1")
                .contains("OVERDUE,0");
    }
}
