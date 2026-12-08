package com.example.repair.adapter.out.csv;

import com.example.repair.application.WorkloadReport;
import com.example.repair.config.ReportProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

// Exports the workload report as a CSV file.
// The content is written to a temporary file inside the target directory
// and then published with an atomic move. A failed update therefore never
// replaces a previously published report.
@Component
public class CsvWorkloadReportExporter {

    static final String REPORT_FILE_NAME = "workload-report.csv";

    private final ReportProperties properties;
    private final CsvReportFormatter formatter;
    private final ReportPublisher publisher;

    public CsvWorkloadReportExporter(
            ReportProperties properties,
            CsvReportFormatter formatter,
            ReportPublisher publisher) {
        this.properties = properties;
        this.formatter = formatter;
        this.publisher = publisher;
    }

    public Path export(WorkloadReport report) {
        Path directory = properties.getDirectory().toAbsolutePath().normalize();
        Path target = directory.resolve(REPORT_FILE_NAME);
        Path temporaryFile = null;
        try {
            // The temporary file must live in the destination directory so the
            // subsequent move can be atomic.
            Files.createDirectories(directory);
            temporaryFile = Files.createTempFile(directory, "workload-report-", ".tmp");
            Files.writeString(temporaryFile, formatter.format(report), StandardCharsets.UTF_8);
            publisher.publish(temporaryFile, target);
            return target;
        } catch (IOException exception) {
            throw new ReportExportException("Could not write the workload report", exception);
        } finally {
            // A successful atomic move has already removed the temporary file.
            deleteQuietly(temporaryFile);
        }
    }

    private static void deleteQuietly(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
        }
    }
}
