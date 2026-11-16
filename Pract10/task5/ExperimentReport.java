package task5;

public record ExperimentReport(
        String label,
        int tasks,
        long waitMillis,
        int poolSize,
        boolean virtualThreads,
        long elapsedMillis,
        int createdThreads,
        int baselinePlatformThreads,
        int peakPlatformThreads,
        int peakConcurrentTasks,
        long heapDeltaBytes) {

    public int extraPlatformThreads() {
        return Math.max(0, peakPlatformThreads - baselinePlatformThreads);
    }
}
