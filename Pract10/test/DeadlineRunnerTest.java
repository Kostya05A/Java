package task6;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeadlineRunnerTest {

    @Test
    void sequentialPipelineCancelsSlowStageAndSkipsRemaining() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            DeadlineRunner runner = new DeadlineRunner(executor);
            StageTask slow = new StageTask("slow", 2_000);
            List<StageOutcome> outcomes = runner.runSequential(
                    List.of(new StageTask("fast", 10), slow, new StageTask("never", 10)),
                    Deadline.after(Duration.ofMillis(250)));

            assertEquals(StageStatus.COMPLETED, outcomes.get(0).status());
            assertEquals(StageStatus.TIMED_OUT, outcomes.get(1).status());
            assertEquals(StageStatus.SKIPPED, outcomes.get(2).status());
            assertTrue(slow.interrupted());
            assertTrue(slow.cleanupDone());
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(2, TimeUnit.SECONDS);
        }
    }

    @Test
    void parallelTasksShareOneBudget() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(3);
        try {
            DeadlineRunner runner = new DeadlineRunner(executor);
            StageTask slow = new StageTask("slow", 2_000);
            List<StageOutcome> outcomes = runner.runParallel(
                    List.of(new StageTask("fast-1", 20),
                            new StageTask("fast-2", 30),
                            slow),
                    Deadline.after(Duration.ofMillis(250)));

            assertTrue(outcomes.stream()
                    .anyMatch(outcome -> outcome.status() == StageStatus.COMPLETED));
            assertTrue(outcomes.stream()
                    .anyMatch(outcome -> outcome.status() == StageStatus.TIMED_OUT
                            || outcome.status() == StageStatus.CANCELLED));
            assertTrue(slow.cleanupDone());
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(2, TimeUnit.SECONDS);
        }
    }
}
