package task2;

import src.Course;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class CourseCardPipeline implements AutoCloseable {
    private static final long SHUTDOWN_SECONDS = 3;

    private final CourseCatalog catalog = new CourseCatalog();
    private final ExecutorService ioExecutor = Executors.newFixedThreadPool(
            2, new NamedThreadFactory("coursehub-io"));
    private final ExecutorService enrollmentExecutor = Executors.newFixedThreadPool(
            2, new NamedThreadFactory("coursehub-enroll"));

    public CompletableFuture<Void> publishCard(long courseId, List<StageTrace> traces) {
        CompletableFuture<Course> loaded = CompletableFuture.supplyAsync(() -> {
            traces.add(StageTrace.capture(
                    "supplyAsync: загрузка курса", "явно задан ioExecutor (coursehub-io)"));
            return catalog.loadCourse(courseId);
        }, ioExecutor);

        CompletableFuture<CourseCard> card = loaded.thenApply(course -> {
            traces.add(StageTrace.capture(
                    "thenApply: построение карточки",
                    "тот же поток, что завершил supplyAsync; новый executor не нужен"));
            return CourseCard.from(course);
        });

        return card.thenAccept(created -> {
            traces.add(StageTrace.capture(
                    "thenAccept: публикация карточки",
                    "тот же поток, что завершил thenApply; вызывающий поток не блокируется"));
            System.out.println("   " + created.formatted());
        });
    }

    public CompletableFuture<List<Enrollment>> loadEnrollments(String userId,
                                                               List<StageTrace> traces) {
        CompletableFuture<UserProfile> user = CompletableFuture.supplyAsync(() -> {
            traces.add(StageTrace.capture(
                    "supplyAsync: загрузка пользователя", "ioExecutor (coursehub-io)"));
            return catalog.loadUser(userId);
        }, ioExecutor);

        return user.thenCompose(profile -> CompletableFuture.supplyAsync(() -> {
            traces.add(StageTrace.capture(
                    "thenCompose: загрузка записей", "enrollmentExecutor (coursehub-enroll)"));
            return catalog.loadEnrollments(profile);
        }, enrollmentExecutor));
    }

    public CompletableFuture<CompletableFuture<List<Enrollment>>> nestedEnrollments(String userId) {
        return CompletableFuture.supplyAsync(() -> catalog.loadUser(userId), ioExecutor)
                .thenApply(profile -> CompletableFuture.supplyAsync(
                        () -> catalog.loadEnrollments(profile), enrollmentExecutor));
    }

    @Override
    public void close() {
        shutdown(ioExecutor);
        shutdown(enrollmentExecutor);
    }

    private static void shutdown(ExecutorService executor) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
                executor.shutdownNow();
                executor.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
    }

    private static final class NamedThreadFactory implements ThreadFactory {
        private final String prefix;
        private final AtomicInteger sequence = new AtomicInteger();

        private NamedThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, prefix + "-" + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    }
}
