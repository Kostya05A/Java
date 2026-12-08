package com.example.repair.adapter.out.csv;

import com.example.repair.application.WorkloadReport;

// Converts a workload report into CSV text.
public interface CsvReportFormatter {

    String format(WorkloadReport report);
}
