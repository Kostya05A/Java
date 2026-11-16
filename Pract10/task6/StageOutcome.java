package task6;

public record StageOutcome(String stage, StageStatus status, long elapsedMillis, String detail) {
}
