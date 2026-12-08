package com.example.repair.domain;

// Sequential ticket workflow: RECEIVED -> IN_PROGRESS -> READY -> ISSUED.
public enum TicketStatus {
    RECEIVED,
    IN_PROGRESS,
    READY,
    ISSUED
}
