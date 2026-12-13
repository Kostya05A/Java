package com.example.repair_desk.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.repair_desk.application.WorkloadReport;
import com.example.repair_desk.application.WorkloadReportExportService;
import com.example.repair_desk.application.WorkloadReportService;
import com.example.repair_desk.web.dto.ExportResult;

import java.nio.file.Path;

@RestController
@RequestMapping("/reports")
public class WorkloadReportController {

    private final WorkloadReportService workloadReportService;
    private final WorkloadReportExportService exportService;

    public WorkloadReportController(
            WorkloadReportService workloadReportService,
            WorkloadReportExportService exportService) {
        this.workloadReportService = workloadReportService;
        this.exportService = exportService;
    }

    @GetMapping("/workload")
    public WorkloadReport workload() {
        return workloadReportService.report();
    }

    @PostMapping("/workload/export")
    public ResponseEntity<ExportResult> export() {
        Path reportFile = exportService.exportReport();
        return ResponseEntity.ok(new ExportResult(reportFile.getFileName().toString()));
    }
}
