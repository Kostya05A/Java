package com.example.repair_shop.infrastructure.config;

import com.example.repair_shop.application.RepairEstimateProvider;
import com.example.repair_shop.application.TicketService;
import com.example.repair_shop.application.TicketSummaryService;
import com.example.repair_shop.application.WorkloadReportExportService;
import com.example.repair_shop.application.WorkloadReportExporter;
import com.example.repair_shop.application.WorkloadReportService;
import com.example.repair_shop.domain.RepairSla;
import com.example.repair_shop.domain.TechnicianRepository;
import com.example.repair_shop.domain.TicketRepository;
import com.example.repair_shop.infrastructure.security.SecurityProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties({
        RepairProperties.class,
        SummaryProperties.class,
        StubProperties.class,
        SecurityProperties.class
})
public class AppConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public RepairSla repairSla(RepairProperties properties) {
        return properties.sla().toRepairSla();
    }

    @Bean
    public TicketService ticketService(
            TicketRepository ticketRepository,
            TechnicianRepository technicianRepository,
            RepairSla repairSla,
            Clock clock) {
        return new TicketService(ticketRepository, technicianRepository, repairSla, clock);
    }

    @Bean
    public WorkloadReportService workloadReportService(
            TicketRepository ticketRepository,
            Clock clock) {
        return new WorkloadReportService(ticketRepository, clock);
    }

    @Bean
    public WorkloadReportExportService workloadReportExportService(
            WorkloadReportService workloadReportService,
            WorkloadReportExporter workloadReportExporter) {
        return new WorkloadReportExportService(workloadReportService, workloadReportExporter);
    }

    @Bean
    public TicketSummaryService ticketSummaryService(
            TicketRepository ticketRepository,
            RepairEstimateProvider repairEstimateProvider,
            Clock clock,
            SummaryProperties summaryProperties) {
        return new TicketSummaryService(
                ticketRepository,
                repairEstimateProvider,
                clock,
                summaryProperties.timeout());
    }
}
