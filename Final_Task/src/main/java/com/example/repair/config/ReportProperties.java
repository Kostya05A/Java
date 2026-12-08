package com.example.repair.config;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.nio.file.Path;

// Binds the directory where the CSV workload report is published.
@Validated
@ConfigurationProperties(prefix = "repair.report")
public class ReportProperties {

    @NotNull
    private Path directory = Path.of("reports");

    public Path getDirectory() {
        return directory;
    }

    public void setDirectory(Path directory) {
        this.directory = directory;
    }
}
