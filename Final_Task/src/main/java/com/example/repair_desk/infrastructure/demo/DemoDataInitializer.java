package com.example.repair_desk.infrastructure.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.example.repair_desk.application.TicketService;
import com.example.repair_desk.domain.Priority;
import com.example.repair_desk.domain.Technician;
import com.example.repair_desk.domain.TechnicianRepository;
import com.example.repair_desk.domain.Ticket;
import com.example.repair_desk.domain.TicketStatus;

@Component
@ConditionalOnProperty(prefix = "repair.demo", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    public static final String TECHNICIAN_ONE = "tech-1";
    public static final String TECHNICIAN_TWO = "tech-2";

    private final TechnicianRepository technicianRepository;
    private final TicketService ticketService;

    public DemoDataInitializer(
            TechnicianRepository technicianRepository,
            TicketService ticketService) {
        this.technicianRepository = technicianRepository;
        this.ticketService = ticketService;
    }

    @Override
    public void run(ApplicationArguments args) {
        technicianRepository.save(new Technician(TECHNICIAN_ONE, "Anna Petrova"));
        technicianRepository.save(new Technician(TECHNICIAN_TWO, "Boris Ivanov"));

        Ticket available = ticketService.createTicket(
                "Smartphone",
                "Does not charge after water damage",
                Priority.URGENT);

        Ticket inProgress = ticketService.createTicket(
                "Laptop",
                "Cooling fan is noisy",
                Priority.NORMAL);
        ticketService.changeStatus(
                inProgress.id(), TicketStatus.IN_PROGRESS, TECHNICIAN_ONE, null);

        Ticket ready = ticketService.createTicket(
                "Tablet",
                "Battery drains in one hour",
                Priority.NORMAL);
        ticketService.changeStatus(
                ready.id(), TicketStatus.IN_PROGRESS, TECHNICIAN_TWO, null);
        ticketService.changeStatus(
                ready.id(), TicketStatus.READY, null, "Replaced the battery");

        Ticket issued = ticketService.createTicket(
                "Monitor",
                "Backlight flickers",
                Priority.URGENT);
        ticketService.changeStatus(
                issued.id(), TicketStatus.IN_PROGRESS, TECHNICIAN_ONE, null);
        ticketService.changeStatus(
                issued.id(), TicketStatus.READY, null, "Replaced the backlight inverter");
        ticketService.changeStatus(
                issued.id(), TicketStatus.ISSUED, null, null);

        ticketService.findTickets(null, null)
                .forEach(ticket -> logTicket(ticket, available));
    }

    private void logTicket(Ticket ticket, Ticket available) {
        String marker = ticket.id().equals(available.id()) ? " (available for assignment)" : "";
        log.info(
                "Demo ticket {}: {} / {} / {}{}",
                ticket.id(),
                ticket.deviceName(),
                ticket.priority(),
                ticket.status(),
                marker);
    }
}
