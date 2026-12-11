package com.example.repair_shop.application;

import com.example.repair_shop.domain.TicketStatus;

import java.util.Map;
import java.util.Objects;

public record WorkloadReport(Map<TicketStatus, Long> byStatus, long overdueCount) {

    public WorkloadReport {
        Objects.requireNonNull(byStatus, "byStatus");
        if (byStatus.size() != TicketStatus.values().length) {
            throw new IllegalArgumentException("Workload report must contain all statuses");
        }
    }
}
