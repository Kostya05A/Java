package com.example.repair_shop.application;

public record Estimate(String value, String error) {

    public static Estimate available(String value) {
        return new Estimate(value, null);
    }

    public static Estimate unavailable(String error) {
        return new Estimate(null, error);
    }

    public boolean successful() {
        return error == null;
    }
}
