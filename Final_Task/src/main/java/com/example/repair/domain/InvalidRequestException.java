package com.example.repair.domain;

// Signals an invalid command payload, for example a missing or blank field.
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
