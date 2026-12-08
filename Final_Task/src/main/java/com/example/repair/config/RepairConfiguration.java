package com.example.repair.config;

import com.example.repair.application.ReportService;
import com.example.repair.application.TicketService;
import com.example.repair.domain.RepairSla;
import com.example.repair.domain.TechnicianRepository;
import com.example.repair.domain.TicketRepository;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

// Wires domain and application objects as Spring beans.
// The application services remain free of Spring annotations and receive
// all dependencies through constructor or factory method parameters.
@Configuration
@EnableConfigurationProperties({SlaProperties.class, ReportProperties.class})
public class RepairConfiguration {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public RepairSla repairSla(SlaProperties properties) {
        return new RepairSla(properties.getNormal(), properties.getUrgent());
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
    public ReportService reportService(TicketRepository ticketRepository, Clock clock) {
        return new ReportService(ticketRepository, clock);
    }
}
