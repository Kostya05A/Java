package com.example.repair_desk.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.repair_desk.application.TicketSummary;
import com.example.repair_desk.application.TicketSummaryService;

@RestController
@RequestMapping("/tickets")
public class TicketSummaryController {

    private final TicketSummaryService summaryService;

    public TicketSummaryController(TicketSummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @GetMapping("/{id}/summary")
    public TicketSummary summary(@PathVariable String id) {
        return summaryService.summarize(id);
    }
}
