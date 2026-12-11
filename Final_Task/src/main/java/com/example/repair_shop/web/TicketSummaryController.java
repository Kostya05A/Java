package com.example.repair_shop.web;

import com.example.repair_shop.application.TicketSummary;
import com.example.repair_shop.application.TicketSummaryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
