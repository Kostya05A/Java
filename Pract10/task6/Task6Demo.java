package task6;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class Task6Demo {
    private static final long SHUTDOWN_SECONDS = 3;

    private Task6Demo() {
    }

    public static void main(String[] args) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(
                4, new NamedThreadFactory("coursehub-deadline"));
        try {
            DeadlineRunner runner = new DeadlineRunner(executor);

            System.out.println("1. Общий бюджет 700 ms: последовательные стадии успевают");
            List<StageTask> successStages = List.of(
                    new StageTask("loadCourse", 80),
                    new StageTask("loadUser", 120),
                    new StageTask("loadEnrollments", 160),
                    new StageTask("renderCard", 50));
            Deadline successDeadline = Deadline.after(Duration.ofMillis(700));
            List<StageOutcome> success = runner.runSequential(successStages, successDeadline);
            print(success);
            System.out.println("   Остаток бюджета после пайплайна: "
                    + successDeadline.remainingMillis() + " ms");
            System.out.println();

            System.out.println("2. Общий бюджет 300 ms: стадия loadEnrollments не успевает");
            StageTask slowEnrollments = new StageTask("loadEnrollments", 500);
            List<StageTask> timeoutStages = List.of(
                    new StageTask("loadCourse", 80),
                    new StageTask("loadUser", 120),
                    slowEnrollments,
                    new StageTask("renderCard", 40));
            Deadline timeoutDeadline = Deadline.after(Duration.ofMillis(300));
            List<StageOutcome> timedOut = runner.runSequential(timeoutStages, timeoutDeadline);
            print(timedOut);
            System.out.println("   loadEnrollments: interrupt=" + slowEnrollments.interrupted()
                    + ", cleanup=" + slowEnrollments.cleanupDone());
            System.out.println();

            System.out.println("3. Параллельные подзадачи делят тот же deadline");
            StageTask course = new StageTask("course", 80);
            StageTask user = new StageTask("user", 100);
            StageTask enrollments = new StageTask("enrollments", 400);
            Deadline parallelDeadline = Deadline.after(Duration.ofMillis(250));
            List<StageOutcome> parallel = runner.runParallel(
                    List.of(course, user, enrollments), parallelDeadline);
            print(parallel);
            System.out.println("   enrollments: interrupt=" + enrollments.interrupted()
                    + ", cleanup=" + enrollments.cleanupDone());

            explain();
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS);
        }
    }

    private static void print(List<StageOutcome> outcomes) {
        for (StageOutcome outcome : outcomes) {
            System.out.printf("   %-16s %-10s %4d ms  %s%n",
                    outcome.stage(), outcome.status(),
                    outcome.elapsedMillis(), outcome.detail());
        }
    }

    private static void explain() {
        System.out.println();
        System.out.println("Почему так:");
        System.out.println("  - Deadline хранит момент окончания в System.nanoTime(): это монотонные часы,");
        System.out.println("    их не переводят назад изменения системного времени.");
        System.out.println("  - Перед каждой стадией вычисляется remainingNanos() от одного общего бюджета.");
        System.out.println("    Future.get(remaining) не даёт стадии выйти за deadline.");
        System.out.println("  - При timeout выполняется cancel(true), затем ожидание cleanup через latch;");
        System.out.println("    следующие стадии не запускаются, потому что их результат уже не нужен.");
        System.out.println("  - Structured concurrency (preview API здесь не используется) решила бы это");
        System.out.println("    декларативно: scope владеет подзадачами, автоматически отменяет их при");
        System.out.println("    выходе/ошибке, ждёт завершения и не оставляет «сирот».");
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
