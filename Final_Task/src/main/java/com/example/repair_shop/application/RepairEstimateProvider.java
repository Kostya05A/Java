package com.example.repair_shop.application;

import com.example.repair_shop.domain.Ticket;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

public interface RepairEstimateProvider {

    CompletableFuture<Estimate> partsAvailability(Ticket ticket, Duration timeout);

    CompletableFuture<Estimate> deliveryEstimate(Ticket ticket, Duration timeout);
}
