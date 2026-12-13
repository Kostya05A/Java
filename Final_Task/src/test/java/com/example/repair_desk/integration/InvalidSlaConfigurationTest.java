package com.example.repair_desk.integration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import com.example.repair_desk.infrastructure.config.RepairProperties;

import static org.assertj.core.api.Assertions.assertThat;

class InvalidSlaConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class)
            .withPropertyValues(
                    "repair.sla.normal=48h",
                    "repair.report.directory=target/test-reports");

    @Test
    void refusesToStartWhenUrgentSlaIsNotShorterThanNormal() {
        runner.withPropertyValues("repair.sla.urgent=48h")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void refusesToStartWhenSlaIsMissing() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Test
    void startsWithValidSlaConfiguration() {
        runner.withPropertyValues("repair.sla.urgent=8h")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(RepairProperties.class);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(RepairProperties.class)
    static class PropertiesConfiguration {
    }
}
