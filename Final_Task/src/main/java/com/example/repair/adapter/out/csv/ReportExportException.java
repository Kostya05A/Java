package com.example.repair.adapter.out.csv;

// Signals that the workload report could not be written or published.
public class ReportExportException extends RuntimeException {

    public ReportExportException(String message) {
        super(message);
    }

    public ReportExportException(String message, Throwable cause) {
        super(message, cause);
    }
}
