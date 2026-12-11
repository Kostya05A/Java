package com.example.repair_shop.application;

import java.nio.file.Path;
import java.util.Objects;

public class WorkloadReportExportService {

    private final WorkloadReportService reportService;
    private final WorkloadReportExporter exporter;

    public WorkloadReportExportService(
            WorkloadReportService reportService,
            WorkloadReportExporter exporter) {
        this.reportService = Objects.requireNonNull(reportService, "reportService");
        this.exporter = Objects.requireNonNull(exporter, "exporter");
    }

    public Path exportReport() {
        return exporter.export(reportService.report());
    }
}
