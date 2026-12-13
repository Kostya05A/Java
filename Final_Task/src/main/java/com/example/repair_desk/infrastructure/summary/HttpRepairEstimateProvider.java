package com.example.repair_desk.infrastructure.summary;

import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import com.example.repair_desk.application.Estimate;
import com.example.repair_desk.application.EstimateTimeoutException;
import com.example.repair_desk.application.RepairEstimateProvider;
import com.example.repair_desk.domain.Ticket;
import com.example.repair_desk.infrastructure.config.SummaryProperties;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

@Component
public class HttpRepairEstimateProvider implements RepairEstimateProvider {

    private final HttpClient httpClient;
    private final SummaryProperties properties;

    public HttpRepairEstimateProvider(SummaryProperties properties) {
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.timeout())
                .build();
    }

    @Override
    public CompletableFuture<Estimate> partsAvailability(Ticket ticket, Duration timeout) {
        return call(uri(properties.partsUrl(), ticket), timeout);
    }

    @Override
    public CompletableFuture<Estimate> deliveryEstimate(Ticket ticket, Duration timeout) {
        return call(uri(properties.deliveryUrl(), ticket), timeout);
    }

    private CompletableFuture<Estimate> call(URI uri, Duration timeout) {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(timeout)
                .header("Accept", "text/plain")
                .GET()
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .handle((response, throwable) -> {
                    if (throwable != null) {
                        Throwable cause = unwrap(throwable);
                        if (cause instanceof HttpTimeoutException) {
                            throw new CompletionException(
                                    new EstimateTimeoutException("estimate source timed out"));
                        }
                        throw new CompletionException(cause);
                    }
                    if (response.statusCode() < 200 || response.statusCode() >= 300) {
                        throw new CompletionException(new IllegalStateException(
                                "estimate source returned HTTP " + response.statusCode()));
                    }
                    String body = response.body() == null ? "" : response.body().trim();
                    if (body.isEmpty()) {
                        throw new CompletionException(
                                new IllegalStateException("estimate source returned an empty response"));
                    }
                    return Estimate.available(body);
                });
    }

    private URI uri(URI base, Ticket ticket) {
        return UriComponentsBuilder.fromUri(base)
                .queryParam("ticketId", ticket.id())
                .queryParam("deviceName", ticket.deviceName())
                .queryParam("priority", ticket.priority().name())
                .build()
                .encode()
                .toUri();
    }

    private Throwable unwrap(Throwable throwable) {
        if (throwable instanceof CompletionException && throwable.getCause() != null) {
            return throwable.getCause();
        }
        return throwable;
    }
}
