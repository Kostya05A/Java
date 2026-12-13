package com.example.repair_desk.infrastructure.report;

import org.springframework.stereotype.Component;

import com.example.repair_desk.application.WorkloadReport;
import com.example.repair_desk.application.WorkloadReportExporter;
import com.example.repair_desk.domain.TicketStatus;
import com.example.repair_desk.infrastructure.config.RepairProperties;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class CsvWorkloadReportExporter implements WorkloadReportExporter {

    public static final String REPORT_FILE_NAME = "workload-report.csv";

    private final RepairProperties properties;
    private final AtomicFileMover fileMover;

    public CsvWorkloadReportExporter(RepairProperties properties, AtomicFileMover fileMover) {
        this.properties = properties;
        this.fileMover = fileMover;
    }

    @Override
    public Path export(WorkloadReport report) {
        Path directory = properties.report().directory();
        Path temporaryFile = null;
        try {
            Files.createDirectories(directory);
            temporaryFile = Files.createTempFile(directory, ".workload-report-", ".csv.tmp");
            writeCsv(temporaryFile, report);

            Path target = directory.resolve(REPORT_FILE_NAME);
            fileMover.move(temporaryFile, target);
            return target;
        } catch (AtomicMoveNotSupportedException exception) {
            deleteQuietly(temporaryFile);
            throw new ReportExportException(
                    "Atomic move is not supported in report directory " + directory,
                    exception);
        } catch (IOException exception) {
            deleteQuietly(temporaryFile);
            throw new ReportExportException(
                    "Failed to export workload report to " + directory,
                    exception);
        }
    }

    private void writeCsv(Path file, WorkloadReport report) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write("status,count");
            writer.newLine();
            for (TicketStatus status : TicketStatus.values()) {
                writer.write(status.name());
                writer.write(',');
                writer.write(String.valueOf(report.byStatus().getOrDefault(status, 0L)));
                writer.newLine();
            }
            writer.write("OVERDUE,");
            writer.write(String.valueOf(report.overdueCount()));
            writer.newLine();
        }
    }

    private void deleteQuietly(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
        }
    }
}
