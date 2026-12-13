package com.example.repair_desk.report;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.repair_desk.application.WorkloadReport;
import com.example.repair_desk.domain.TicketStatus;
import com.example.repair_desk.infrastructure.config.RepairProperties;
import com.example.repair_desk.infrastructure.report.CsvWorkloadReportExporter;
import com.example.repair_desk.infrastructure.report.ReportExportException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.EnumMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvWorkloadReportExporterTest {

    @TempDir
    Path directory;

    @Test
    void publishesUtf8CsvReportAtomically() throws IOException {
        CsvWorkloadReportExporter exporter = exporter((source, target) ->
                Files.move(source, target, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING));

        Path file = exporter.export(report());

        assertThat(file).exists();
        String content = Files.readString(file, StandardCharsets.UTF_8);
        assertThat(content).startsWith("status,count\n");
        assertThat(content).contains("RECEIVED,2\n");
        assertThat(content).contains("IN_PROGRESS,1\n");
        assertThat(content).contains("READY,0\n");
        assertThat(content).contains("ISSUED,1\n");
        assertThat(content).contains("OVERDUE,3\n");
    }

    @Test
    void failedAtomicMoveKeepsPreviouslyPublishedReport() throws IOException {
        CsvWorkloadReportExporter exporter = exporter((source, target) -> {
            throw new AtomicMoveNotSupportedException(
                    source.toString(), target.toString(), "atomic move not supported");
        });
        Path published = directory.resolve(CsvWorkloadReportExporter.REPORT_FILE_NAME);
        Files.writeString(published, "old report", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> exporter.export(report()))
                .isInstanceOf(ReportExportException.class)
                .hasMessageContaining("Atomic move is not supported");

        assertThat(published).hasContent("old report");
    }

    private CsvWorkloadReportExporter exporter(
            com.example.repair_desk.infrastructure.report.AtomicFileMover mover) {
        RepairProperties properties = new RepairProperties(
                new RepairProperties.Sla(Duration.ofHours(48), Duration.ofHours(8)),
                new RepairProperties.Report(directory));
        return new CsvWorkloadReportExporter(properties, mover);
    }

    private WorkloadReport report() {
        EnumMap<TicketStatus, Long> byStatus = new EnumMap<>(TicketStatus.class);
        byStatus.put(TicketStatus.RECEIVED, 2L);
        byStatus.put(TicketStatus.IN_PROGRESS, 1L);
        byStatus.put(TicketStatus.READY, 0L);
        byStatus.put(TicketStatus.ISSUED, 1L);
        return new WorkloadReport(byStatus, 3);
    }
}
