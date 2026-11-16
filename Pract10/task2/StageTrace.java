package task2;

public record StageTrace(String stage, String threadName, String executorNote) {
    public static StageTrace capture(String stage, String executorNote) {
        return new StageTrace(stage, Thread.currentThread().getName(), executorNote);
    }
}
