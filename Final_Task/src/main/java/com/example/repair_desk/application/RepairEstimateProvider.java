package com.example.repair_desk.application;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import com.example.repair_desk.domain.Ticket;

public interface RepairEstimateProvider {

    CompletableFuture<Estimate> partsAvailability(Ticket ticket, Duration timeout);

    CompletableFuture<Estimate> deliveryEstimate(Ticket ticket, Duration timeout);
}
