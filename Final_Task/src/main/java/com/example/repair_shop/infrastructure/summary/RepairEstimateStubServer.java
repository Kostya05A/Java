package com.example.repair_shop.infrastructure.summary;

import com.example.repair_shop.infrastructure.config.StubProperties;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

@Component
@ConditionalOnProperty(
        prefix = "repair.stubs",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class RepairEstimateStubServer implements SmartLifecycle {

    private final StubProperties properties;
    private HttpServer partsServer;
    private HttpServer deliveryServer;
    private volatile boolean running;

    public RepairEstimateStubServer(StubProperties properties) {
        this.properties = properties;
    }

    @Override
    public void start() {
        try {
            partsServer = startServer(
                    properties.partsPort(),
                    "/parts",
                    "parts",
                    properties.partsDelay());
            deliveryServer = startServer(
                    properties.deliveryPort(),
                    "/delivery",
                    "delivery",
                    properties.deliveryDelay());
            running = true;
        } catch (IOException exception) {
            stopServers();
            throw new IllegalStateException("Failed to start repair estimate stubs", exception);
        }
    }

    @Override
    public void stop() {
        stopServers();
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private HttpServer startServer(int port, String path, String kind, Duration delay)
            throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        server.createContext(path, exchange -> handle(exchange, kind, delay));
        server.start();
        return server;
    }

    private void handle(HttpExchange exchange, String kind, Duration delay) throws IOException {
        try {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 405, "Method not allowed");
                return;
            }
            sleep(delay);
            Map<String, String> query = query(exchange.getRequestURI().getRawQuery());
            String deviceName = query.getOrDefault("deviceName", "device");
            String priority = query.getOrDefault("priority", "NORMAL");
            String response = switch (kind) {
                case "parts" -> "Parts for " + deviceName + ": in stock";
                case "delivery" -> "URGENT".equals(priority) ? "Delivery: 1-2 days" : "Delivery: 3-5 days";
                default -> "Unknown estimate";
            };
            send(exchange, 200, response);
        } finally {
            exchange.close();
        }
    }

    private void sleep(Duration delay) {
        if (delay == null || delay.isZero() || delay.isNegative()) {
            return;
        }
        try {
            Thread.sleep(delay.toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private void send(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private Map<String, String> query(String rawQuery) {
        Map<String, String> result = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return result;
        }
        Arrays.stream(rawQuery.split("&"))
                .map(parameter -> parameter.split("=", 2))
                .filter(parts -> parts.length == 2)
                .forEach(parts -> result.put(
                        decode(parts[0]),
                        decode(parts[1])));
        return result;
    }

    private String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private void stopServers() {
        if (partsServer != null) {
            partsServer.stop(0);
            partsServer = null;
        }
        if (deliveryServer != null) {
            deliveryServer.stop(0);
            deliveryServer = null;
        }
    }
}
