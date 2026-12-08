package com.example.repair.adapter.out.csv;

import com.example.repair.application.WorkloadReport;
import com.example.repair.config.ReportProperties;
import com.example.repair.domain.TicketStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvWorkloadReportExporterTest {

    @TempDir
    Path directory;

    @Test
    void writesCsvWithHeaderAndUtf8() throws Exception {
        CsvWorkloadReportExporter exporter = exporter(new AtomicReportPublisher());
        WorkloadReport report = report(1, 2, 3, 4, 5);

        Path target = exporter.export(report);

        assertThat(target).isEqualTo(directory.toAbsolutePath().normalize().resolve("workload-report.csv"));
        assertThat(Files.readString(target)).isEqualTo("""
                status,count
                RECEIVED,1
                IN_PROGRESS,2
                READY,3
                ISSUED,4
                OVERDUE,5
                """);

        Path replaced = exporter.export(report(9, 8, 7, 6, 5));
        assertThat(replaced).isEqualTo(target);
        assertThat(Files.readString(target)).isEqualTo("""
                status,count
                RECEIVED,9
                IN_PROGRESS,8
                READY,7
                ISSUED,6
                OVERDUE,5
                """);
    }

    // Simulates a failed publication after a successful first export.
    @Test
    void failedPublicationKeepsPreviousReportAndRemovesTemporaryFile() throws Exception {
        AtomicInteger publications = new AtomicInteger();
        ReportPublisher flakyPublisher = (temporaryFile, targetFile) -> {
            if (publications.incrementAndGet() == 1) {
                new AtomicReportPublisher().publish(temporaryFile, targetFile);
            } else {
                throw new ReportExportException("Simulated publication failure");
            }
        };
        CsvWorkloadReportExporter exporter = exporter(flakyPublisher);

        Path target = exporter.export(report(1, 0, 0, 0, 0));
        String published = Files.readString(target);

        assertThatThrownBy(() -> exporter.export(report(9, 9, 9, 9, 9)))
                .isInstanceOf(ReportExportException.class);

        assertThat(Files.readString(target)).isEqualTo(published);
        try (Stream<Path> files = Files.list(directory)) {
            assertThat(files.map(path -> path.getFileName().toString()).toList())
                    .containsExactly("workload-report.csv");
        }
    }

    private CsvWorkloadReportExporter exporter(ReportPublisher publisher) {
        ReportProperties properties = new ReportProperties();
        properties.setDirectory(directory);
        return new CsvWorkloadReportExporter(properties, new DefaultCsvReportFormatter(), publisher);
    }

    private static WorkloadReport report(long received, long inProgress, long ready, long issued, long overdue) {
        Map<TicketStatus, Long> byStatus = new EnumMap<>(TicketStatus.class);
        byStatus.put(TicketStatus.RECEIVED, received);
        byStatus.put(TicketStatus.IN_PROGRESS, inProgress);
        byStatus.put(TicketStatus.READY, ready);
        byStatus.put(TicketStatus.ISSUED, issued);
        return new WorkloadReport(byStatus, overdue);
    }
}
