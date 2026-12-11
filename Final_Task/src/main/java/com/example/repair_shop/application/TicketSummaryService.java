package com.example.repair_shop.application;

import com.example.repair_shop.domain.Ticket;
import com.example.repair_shop.domain.TicketRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

public class TicketSummaryService {

    private final TicketRepository ticketRepository;
    private final RepairEstimateProvider estimateProvider;
    private final Clock clock;
    private final Duration timeout;

    public TicketSummaryService(
            TicketRepository ticketRepository,
            RepairEstimateProvider estimateProvider,
            Clock clock,
            Duration timeout) {
        this.ticketRepository = Objects.requireNonNull(ticketRepository, "ticketRepository");
        this.estimateProvider = Objects.requireNonNull(estimateProvider, "estimateProvider");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("Summary timeout must be positive");
        }
    }

    public TicketSummary summarize(String ticketId) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new TicketNotFoundException(ticketId));

        Instant deadline = clock.instant().plus(timeout);
        CompletableFuture<Estimate> parts = callSafely(
                () -> estimateProvider.partsAvailability(ticket, timeout));
        CompletableFuture<Estimate> delivery = callSafely(
                () -> estimateProvider.deliveryEstimate(ticket, timeout));

        awaitUntil(parts, delivery, deadline);

        Estimate timeoutEstimate = Estimate.unavailable("timeout");
        return new TicketSummary(
                ticket.id(),
                ticket.status(),
                result(parts, timeoutEstimate),
                result(delivery, timeoutEstimate));
    }

    private CompletableFuture<Estimate> callSafely(Supplier<CompletableFuture<Estimate>> call) {
        try {
            CompletableFuture<Estimate> future = call.get();
            if (future == null) {
                return CompletableFuture.completedFuture(
                        Estimate.unavailable("empty response from estimate source"));
            }
            return future.handle((estimate, throwable) -> throwable == null
                    ? (estimate == null ? Estimate.unavailable("empty estimate") : estimate)
                    : failure(throwable));
        } catch (RuntimeException exception) {
            return CompletableFuture.completedFuture(failure(exception));
        }
    }

    private void awaitUntil(
            CompletableFuture<Estimate> parts,
            CompletableFuture<Estimate> delivery,
            Instant deadline) {
        long remainingMillis = Math.max(0, Duration.between(clock.instant(), deadline).toMillis());
        try {
            CompletableFuture.allOf(parts, delivery)
                    .get(remainingMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException exception) {
            parts.cancel(true);
            delivery.cancel(true);
        }
    }

    private Estimate result(CompletableFuture<Estimate> future, Estimate fallback) {
        if (!future.isDone() || future.isCompletedExceptionally() || future.isCancelled()) {
            return fallback;
        }
        return future.getNow(fallback);
    }

    private Estimate failure(Throwable throwable) {
        Throwable cause = unwrap(throwable);
        if (cause instanceof EstimateTimeoutException
                || cause instanceof TimeoutException
                || cause instanceof CancellationException) {
            return Estimate.unavailable("timeout");
        }
        String message = cause.getMessage();
        return Estimate.unavailable(
                "error: " + (message == null || message.isBlank()
                        ? cause.getClass().getSimpleName()
                        : message));
    }

    private Throwable unwrap(Throwable throwable) {
        if (throwable instanceof CompletionException && throwable.getCause() != null) {
            return throwable.getCause();
        }
        return throwable;
    }
}
