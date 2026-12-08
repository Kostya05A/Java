package com.example.repair.config;

import com.example.repair.application.TicketService;
import com.example.repair.domain.Priority;
import com.example.repair.domain.Technician;
import com.example.repair.domain.TechnicianRepository;
import com.example.repair.domain.Ticket;
import com.example.repair.domain.TicketStatus;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

// Seeds two technicians and tickets in different workflow states.
// The last ticket stays in RECEIVED so it can be used for a live
// assignment demonstration.
@Component
@ConditionalOnProperty(name = "repair.demo-data.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataInitializer implements ApplicationRunner {

    private final TicketService ticketService;
    private final TechnicianRepository technicianRepository;

    public DemoDataInitializer(TicketService ticketService, TechnicianRepository technicianRepository) {
        this.ticketService = ticketService;
        this.technicianRepository = technicianRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Avoid duplicating demo data when the application context is reused.
        if (!technicianRepository.findAll().isEmpty()) {
            return;
        }

        technicianRepository.save(new Technician("tech-1", "Alice"));
        technicianRepository.save(new Technician("tech-2", "Bob"));

        Ticket inProgress = ticketService.create("Laptop", "Does not boot", Priority.URGENT);
        ticketService.changeStatus(inProgress.id(), TicketStatus.IN_PROGRESS, "tech-1", null);

        Ticket ready = ticketService.create("Phone", "Broken screen", Priority.NORMAL);
        ticketService.changeStatus(ready.id(), TicketStatus.IN_PROGRESS, "tech-2", null);
        ticketService.changeStatus(ready.id(), TicketStatus.READY, null, "Screen replaced");

        Ticket issued = ticketService.create("Tablet", "Battery drains quickly", Priority.NORMAL);
        ticketService.changeStatus(issued.id(), TicketStatus.IN_PROGRESS, "tech-2", null);
        ticketService.changeStatus(issued.id(), TicketStatus.READY, null, "Battery replaced");
        ticketService.changeStatus(issued.id(), TicketStatus.ISSUED, null, null);

        ticketService.create("Camera", "Lens is stuck", Priority.URGENT);
    }
}
