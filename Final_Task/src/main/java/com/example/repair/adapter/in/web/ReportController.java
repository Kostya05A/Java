package com.example.repair.adapter.in.web;

import com.example.repair.adapter.out.csv.CsvWorkloadReportExporter;
import com.example.repair.application.ReportService;
import com.example.repair.application.WorkloadReport;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;

// HTTP adapter for the workload report and its CSV export.
@RestController
@RequestMapping("/reports/workload")
public class ReportController {

    private final ReportService reportService;
    private final CsvWorkloadReportExporter exporter;

    public ReportController(ReportService reportService, CsvWorkloadReportExporter exporter) {
        this.reportService = reportService;
        this.exporter = exporter;
    }

    @GetMapping
    public WorkloadReport report() {
        return reportService.generate();
    }

    // Generates the report and publishes it to the configured directory.
    @PostMapping("/export")
    public ExportReportResponse export() {
        WorkloadReport report = reportService.generate();
        Path file = exporter.export(report);
        return new ExportReportResponse(file.toString());
    }
}
