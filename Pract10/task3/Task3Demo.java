package task3;

import src.Course;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class Task3Demo {
    private static final List<Long> COURSE_IDS = List.of(1L, 2L, 7L, 3L, 4L);
    private static final long SHUTDOWN_SECONDS = 3;

    private Task3Demo() {
    }

    public static void main(String[] args) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(
                4, new NamedThreadFactory("coursehub-batch"));
        try {
            CourseBatchLoader loader = new CourseBatchLoader(executor, 50);

            System.out.println("Исходный порядок course ID: " + COURSE_IDS);
            System.out.println();
            System.out.println("1. Частичный результат: ошибки не отменяют успешные загрузки");
            BatchOutcome partial = loader.loadPartial(COURSE_IDS);
            for (LoadResult result : partial.results()) {
                if (result instanceof LoadResult.Success success) {
                    Course course = success.course();
                    System.out.printf("   OK   id=%d title=%s%n", course.id(), course.title());
                } else if (result instanceof LoadResult.Failure failure) {
                    LoadFailure error = failure.failure();
                    System.out.printf("   FAIL id=%d %s%n",
                            error.courseId(), error.message());
                }
            }
            System.out.println("   Успешных=" + partial.courses().size()
                    + ", ошибок=" + partial.failures().size()
                    + "; порядок результатов совпадает с порядком ID.");
            System.out.println();

            System.out.println("2. Fail-fast: первая ошибка завершает весь батч");
            try {
                List<Course> courses = loader.loadFailFast(COURSE_IDS);
                System.out.println("   Неожиданно успешно: " + courses.size());
            } catch (BatchLoadException e) {
                System.out.println("   Батч остановлен: " + e.getMessage());
                System.out.println("   Остальные CompletableFuture отменены; уже начатые");
                System.out.println("   supplyAsync-задачи могут доработать, потому что cancel()");
                System.out.println("   у CompletableFuture не прерывает поток автоматически.");
            }

            explain();
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS);
        }
    }

    private static void explain() {
        System.out.println();
        System.out.println("Почему так:");
        System.out.println("  - CompletableFuture.allOf не возвращает значения: он только ждёт завершения.");
        System.out.println("  - Результаты забираются из futures в исходном порядке и собираются в List<Course>,");
        System.out.println("    поэтому типизация не теряется и порядок не зависит от скорости задач.");
        System.out.println("  - Частичная политика: handle() превращает ошибку в LoadResult.Failure; после allOf");
        System.out.println("    список результатов содержит и успехи, и отказы в порядке входных ID.");
        System.out.println("  - Fail-fast политика: whenComplete первого отказа завершает aggregate");
        System.out.println("    исключением и отменяет остальные future; это fail-fast по смыслу батча.");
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
