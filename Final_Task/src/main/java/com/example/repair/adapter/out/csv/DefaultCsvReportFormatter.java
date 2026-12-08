package com.example.repair.adapter.out.csv;

import com.example.repair.application.WorkloadReport;
import com.example.repair.domain.TicketStatus;
import org.springframework.stereotype.Component;

// Formats the workload report as UTF-8 CSV content.
// The output always contains all four statuses, including zeros, followed
// by the total number of overdue tickets.
@Component
public class DefaultCsvReportFormatter implements CsvReportFormatter {

    @Override
    public String format(WorkloadReport report) {
        StringBuilder csv = new StringBuilder("status,count\n");
        for (TicketStatus status : TicketStatus.values()) {
            csv.append(status)
                    .append(',')
                    .append(report.byStatus().getOrDefault(status, 0L))
                    .append('\n');
        }
        csv.append("OVERDUE,").append(report.overdueCount()).append('\n');
        return csv.toString();
    }
}
