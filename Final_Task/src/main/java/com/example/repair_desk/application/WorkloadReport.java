package com.example.repair_desk.application;

import java.util.Map;
import java.util.Objects;

import com.example.repair_desk.domain.TicketStatus;

public record WorkloadReport(Map<TicketStatus, Long> byStatus, long overdueCount) {

    public WorkloadReport {
        Objects.requireNonNull(byStatus, "byStatus");
        if (byStatus.size() != TicketStatus.values().length) {
            throw new IllegalArgumentException("Workload report must contain all statuses");
        }
    }
}
