package com.example.repair_desk.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.example.repair_desk.domain.RepairSla;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

@ConfigurationProperties(prefix = "repair")
public record RepairProperties(Sla sla, Report report) {

    public RepairProperties {
        Objects.requireNonNull(sla, "repair.sla configuration is required");
        Objects.requireNonNull(report, "repair.report configuration is required");
    }

    public record Sla(Duration normal, Duration urgent) {

        public Sla {
            new RepairSla(normal, urgent);
        }

        public RepairSla toRepairSla() {
            return new RepairSla(normal, urgent);
        }
    }

    public record Report(Path directory) {

        public Report {
            Objects.requireNonNull(directory, "repair.report.directory is required");
        }
    }
}
