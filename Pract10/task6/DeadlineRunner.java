package task6;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class DeadlineRunner {
    private static final Duration CLEANUP_GRACE = Duration.ofSeconds(1);

    private final ExecutorService executor;

    public DeadlineRunner(ExecutorService executor) {
        this.executor = executor;
    }

    public List<StageOutcome> runSequential(List<StageTask> stages, Deadline deadline)
            throws InterruptedException {
        List<StageOutcome> outcomes = new ArrayList<>(stages.size());
        boolean aborted = false;

        for (StageTask stage : stages) {
            long remaining = deadline.remainingNanos();
            if (aborted || remaining <= 0) {
                outcomes.add(new StageOutcome(stage.name(), StageStatus.SKIPPED, 0,
                        aborted ? "пропущена после отказа" : "deadline истёк до старта"));
                continue;
            }

            System.out.printf("   remaining before %-16s = %d ms%n",
                    stage.name(), TimeUnit.NANOSECONDS.toMillis(remaining));
            long startedAt = System.nanoTime();
            Future<String> future = executor.submit(stage);
            try {
                String result = future.get(remaining, TimeUnit.NANOSECONDS);
                outcomes.add(new StageOutcome(stage.name(), StageStatus.COMPLETED,
                        elapsedMillis(startedAt), result));
            } catch (TimeoutException e) {
                future.cancel(true);
                boolean cleaned = stage.awaitFinished(CLEANUP_GRACE);
                outcomes.add(new StageOutcome(stage.name(), StageStatus.TIMED_OUT,
                        elapsedMillis(startedAt),
                        cleaned ? "cancel(true), cleanup завершён"
                                : "cancel(true), cleanup не подтверждён"));
                aborted = true;
            } catch (ExecutionException e) {
                outcomes.add(new StageOutcome(stage.name(), StageStatus.FAILED,
                        elapsedMillis(startedAt), rootMessage(e)));
                aborted = true;
            } catch (InterruptedException e) {
                future.cancel(true);
                stage.awaitFinished(CLEANUP_GRACE);
                Thread.currentThread().interrupt();
                throw e;
            }
        }
        return List.copyOf(outcomes);
    }

    public List<StageOutcome> runParallel(List<StageTask> stages, Deadline deadline)
            throws InterruptedException {
        StageOutcome[] results = new StageOutcome[stages.size()];
        List<StageTask> submitted = new ArrayList<>();
        List<Integer> submittedIndexes = new ArrayList<>();
        List<Future<String>> futures = new ArrayList<>();

        for (int i = 0; i < stages.size(); i++) {
            StageTask stage = stages.get(i);
            if (deadline.expired()) {
                results[i] = new StageOutcome(stage.name(), StageStatus.SKIPPED, 0,
                        "deadline истёк до старта");
                continue;
            }
            submitted.add(stage);
            submittedIndexes.add(i);
            futures.add(executor.submit(stage));
        }

        int timeoutIndex = -1;
        boolean failed = false;

        for (int i = 0; i < futures.size(); i++) {
            long remaining = deadline.remainingNanos();
            if (remaining <= 0) {
                timeoutIndex = i;
                break;
            }
            try {
                futures.get(i).get(remaining, TimeUnit.NANOSECONDS);
            } catch (TimeoutException e) {
                timeoutIndex = i;
                break;
            } catch (ExecutionException e) {
                failed = true;
                results[submittedIndexes.get(i)] = new StageOutcome(
                        submitted.get(i).name(), StageStatus.FAILED,
                        submitted.get(i).elapsedMillis(), rootMessage(e));
                break;
            } catch (InterruptedException e) {
                cancelAll(futures);
                awaitAll(submitted);
                Thread.currentThread().interrupt();
                throw e;
            }
        }

        if (timeoutIndex >= 0 || failed) {
            cancelAll(futures);
            awaitAll(submitted);
        }

        for (int i = 0; i < futures.size(); i++) {
            int stageIndex = submittedIndexes.get(i);
            if (results[stageIndex] != null) {
                continue;
            }
            StageTask stage = submitted.get(i);
            Future<String> future = futures.get(i);
            long elapsed = stage.elapsedMillis();

            if (future.isCancelled()) {
                StageStatus status = i == timeoutIndex
                        ? StageStatus.TIMED_OUT : StageStatus.CANCELLED;
                results[stageIndex] = new StageOutcome(stage.name(), status, elapsed,
                        stage.cleanupDone() ? "отменена, cleanup завершён"
                                : "отменена, cleanup не подтверждён");
                continue;
            }

            try {
                String value = future.get();
                results[stageIndex] = new StageOutcome(stage.name(), StageStatus.COMPLETED,
                        elapsed, value);
            } catch (CancellationException e) {
                results[stageIndex] = new StageOutcome(stage.name(), StageStatus.CANCELLED,
                        elapsed, "future отменён");
            } catch (ExecutionException e) {
                results[stageIndex] = new StageOutcome(stage.name(), StageStatus.FAILED,
                        elapsed, rootMessage(e));
            }
        }

        List<StageOutcome> ordered = new ArrayList<>(stages.size());
        for (StageOutcome result : results) {
            ordered.add(result);
        }
        return List.copyOf(ordered);
    }

    private static void cancelAll(List<Future<String>> futures) {
        for (Future<String> future : futures) {
            future.cancel(true);
        }
    }

    private static void awaitAll(List<StageTask> stages) {
        for (StageTask stage : stages) {
            stage.awaitFinished(CLEANUP_GRACE);
        }
    }

    private static long elapsedMillis(long startedAtNanos) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAtNanos);
    }

    private static String rootMessage(ExecutionException e) {
        Throwable cause = e.getCause() == null ? e : e.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
