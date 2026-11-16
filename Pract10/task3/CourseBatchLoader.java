package task3;

import src.Course;
import src.CourseFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

public final class CourseBatchLoader {
    private final ExecutorService executor;
    private final long latencyMillis;

    public CourseBatchLoader(ExecutorService executor, long latencyMillis) {
        this.executor = executor;
        this.latencyMillis = latencyMillis;
    }

    public BatchOutcome loadPartial(List<Long> courseIds) {
        List<CompletableFuture<LoadResult>> futures = courseIds.stream()
                .map(id -> CompletableFuture.supplyAsync(() -> loadCourse(id), executor)
                        .<LoadResult>handle((course, error) -> error == null
                                ? new LoadResult.Success(course)
                                : new LoadResult.Failure(
                                        new LoadFailure(id, rootMessage(error)))))
                .toList();

        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();

        List<LoadResult> results = new ArrayList<>(futures.size());
        for (CompletableFuture<LoadResult> future : futures) {
            results.add(future.join());
        }
        return new BatchOutcome(results);
    }

    public List<Course> loadFailFast(List<Long> courseIds) {
        List<CompletableFuture<Course>> futures = courseIds.stream()
                .map(id -> CompletableFuture.supplyAsync(() -> loadCourse(id), executor))
                .toList();

        CompletableFuture<List<Course>> aggregate = new CompletableFuture<>();
        AtomicBoolean failed = new AtomicBoolean();

        for (int i = 0; i < futures.size(); i++) {
            long courseId = courseIds.get(i);
            CompletableFuture<Course> future = futures.get(i);
            future.whenComplete((course, error) -> {
                if (error != null) {
                    if (failed.compareAndSet(false, true)) {
                        LoadFailure failure = new LoadFailure(courseId, rootMessage(error));
                        aggregate.completeExceptionally(
                                new BatchLoadException(failure, unwrap(error)));
                        for (CompletableFuture<Course> other : futures) {
                            if (other != future) {
                                other.cancel(true);
                            }
                        }
                    }
                    return;
                }

                boolean allDone = futures.stream().allMatch(CompletableFuture::isDone);
                if (!failed.get() && allDone && !aggregate.isDone()) {
                    List<Course> ordered = new ArrayList<>(futures.size());
                    for (CompletableFuture<Course> completed : futures) {
                        ordered.add(completed.join());
                    }
                    aggregate.complete(ordered);
                }
            });
        }

        try {
            return aggregate.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof BatchLoadException batchLoadException) {
                throw batchLoadException;
            }
            throw new BatchLoadException(new LoadFailure(-1, rootMessage(e)), unwrap(e));
        }
    }

    private Course loadCourse(long courseId) {
        try {
            Thread.sleep(latencyMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Загрузка курса " + courseId + " прервана", e);
        }
        if (courseId <= 0 || courseId % 7 == 0) {
            throw new IllegalStateException("курс " + courseId + " недоступен");
        }
        return CourseFactory.create(courseId, "Course #" + courseId,
                16 + (int) (courseId % 20));
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = unwrap(error);
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    private static Throwable unwrap(Throwable error) {
        Throwable current = error;
        while ((current instanceof CompletionException
                || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }
}
