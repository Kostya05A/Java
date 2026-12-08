package com.example.repair.application;

import com.example.repair.domain.TicketStatus;

import java.util.Map;

// Read model returned by the workload report endpoint and CSV exporter.
public record WorkloadReport(Map<TicketStatus, Long> byStatus, long overdueCount) {
}
