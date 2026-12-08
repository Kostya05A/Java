package com.example.repair.integration;

import com.example.repair.RepairApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

class InvalidSlaConfigurationTest {

    // Command-line properties have higher precedence than application.yml.
    @Test
    void startupFailsWhenUrgentSlaIsNotShorterThanNormal() {
        SpringApplicationBuilder builder = new SpringApplicationBuilder(RepairApplication.class)
                .properties("spring.main.banner-mode=off");

        try (ConfigurableApplicationContext ignored = builder.run(
                "--repair.sla.normal=48h",
                "--repair.sla.urgent=60h",
                "--repair.demo-data.enabled=false",
                "--server.port=0",
                "--spring.main.web-application-type=none")) {
            fail("Application started with an invalid SLA configuration");
        } catch (Exception exception) {
            assertThat(allMessages(exception)).containsIgnoringCase("repair.sla.urgent");
        }
    }

    private static String allMessages(Throwable throwable) {
        StringBuilder messages = new StringBuilder();
        Throwable current = throwable;
        while (current != null) {
            if (current.getMessage() != null) {
                messages.append(current.getMessage()).append('\n');
            }
            current = current.getCause();
        }
        return messages.toString();
    }
}
