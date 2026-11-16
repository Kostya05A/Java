package task1;

import src.Course;
import src.CourseFactory;

import java.io.IOException;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

public final class Task1Demo {
    private static final long SHUTDOWN_SECONDS = 3;

    private Task1Demo() {
    }

    public static void main(String[] args) throws Exception {
        runnableVsCallable();
        timeoutAndComputationFailure();
        cancelLongTask();
        explainInterrupt();
    }

    private static void runnableVsCallable() throws Exception {
        System.out.println("1. Runnable и Callable");
        ExecutorService executor = Executors.newFixedThreadPool(2, new NamedThreadFactory("task1-cf"));
        try {
            Callable<Course> callable = () -> CourseFactory.create(7L, "Java Concurrency", 32);
            Future<Course> callableFuture = executor.submit(callable);

            Runnable runnable = () -> System.out.println(
                    "   Runnable выполняется в " + Thread.currentThread().getName());
            Future<?> runnableFuture = executor.submit(runnable);

            Course course = callableFuture.get(2, TimeUnit.SECONDS);
            Object runnableResult = runnableFuture.get(2, TimeUnit.SECONDS);
            System.out.println("   Callable вернул Course: " + course.title());
            System.out.println("   Runnable вернул: " + runnableResult
                    + " (Future<?> не даёт значения)");

            Callable<String> failing = () -> {
                throw new IOException("имитация сетевой ошибки");
            };
            Future<String> failed = executor.submit(failing);
            try {
                failed.get(2, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                Throwable cause = e.getCause();
                System.out.println("   Callable может бросить checked exception: "
                        + cause.getClass().getSimpleName() + " -> " + cause.getMessage());
            } catch (TimeoutException e) {
                System.out.println("   Неожиданный timeout");
            }

            System.out.println("   Runnable не может пробросить checked exception из run():");
            System.out.println("   его нужно обработать внутри, иначе Future<?> увидит только unchecked.");
        } finally {
            shutdown(executor);
        }
        System.out.println();
    }

    private static void timeoutAndComputationFailure() throws Exception {
        System.out.println("2. Timeout вычисления и ошибка вычисления");
        ExecutorService executor = Executors.newSingleThreadExecutor(
                new NamedThreadFactory("task1-timeout"));
        try {
            CourseLoadTask slowTask = new CourseLoadTask(9L, 1_200);
            Future<Course> slowFuture = executor.submit(slowTask);
            if (!slowTask.awaitStarted(1, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Задача не стартовала");
            }

            try {
                slowFuture.get(120, TimeUnit.MILLISECONDS);
                System.out.println("   Задача неожиданно успела завершиться");
            } catch (TimeoutException e) {
                System.out.println("   TimeoutException: за 120 ms вычисление не завершилось.");
                System.out.println("   Это timeout, а не ошибка вычисления.");
                System.out.println("   Не вызываем get() повторно без нового бюджета времени.");
                slowFuture.cancel(true);
                try {
                    slowFuture.get(1, TimeUnit.SECONDS);
                } catch (CancellationException cancelled) {
                    System.out.println("   После cancel(true) Future находится в состоянии cancelled.");
                }
                slowTask.awaitFinished(1, TimeUnit.SECONDS);
                System.out.println("   interrupt получен=" + slowTask.interrupted()
                        + ", флаг восстановлен=" + slowTask.interruptRestored()
                        + ", ресурс закрыт=" + slowTask.resource().isClosed());
            }

            Callable<Course> broken = () -> {
                throw new IllegalStateException("данные курса повреждены");
            };
            Future<Course> brokenFuture = executor.submit(broken);
            try {
                brokenFuture.get(1, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                System.out.println("   ExecutionException: вычисление завершилось ошибкой: "
                        + e.getCause().getMessage());
            }
        } finally {
            shutdown(executor);
        }
        System.out.println();
    }

    private static void cancelLongTask() throws Exception {
        System.out.println("3. Отмена долгой задачи");
        ExecutorService executor = Executors.newSingleThreadExecutor(
                new NamedThreadFactory("task1-cancel"));
        try {
            CourseLoadTask longTask = new CourseLoadTask(42L, 5_000);
            Future<Course> future = executor.submit(longTask);
            if (!longTask.awaitStarted(1, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Долгая задача не стартовала");
            }

            boolean cancelled = future.cancel(true);
            boolean finished = longTask.awaitFinished(1, TimeUnit.SECONDS);
            System.out.println("   cancel(true)=" + cancelled
                    + ", задача увидела interrupt=" + longTask.interrupted()
                    + ", cleanup завершён=" + finished
                    + ", ресурс закрыт=" + longTask.resource().isClosed());
            System.out.println("   Флаг прерывания восстановлен=" + longTask.interruptRestored()
                    + " (сигнал не потерян для вызывающего кода)");
        } finally {
            shutdown(executor);
        }
        System.out.println();
    }

    private static void explainInterrupt() {
        System.out.println("Почему interrupt — запрос, а не принудительное убийство:");
        System.out.println("  - cancel(true) лишь выставляет флаг прерывания и прерывает блокирующие");
        System.out.println("    операции вроде sleep/wait/take; задача сама решает, как завершиться.");
        System.out.println("  - Если код игнорирует interrupt, поток продолжит выполняться. Принудительно");
        System.out.println("    остановить поток безопасно нельзя: Thread.stop оставил бы общие данные");
        System.out.println("    в несогласованном состоянии.");
        System.out.println("  - Кооперативная задача ловит InterruptedException, освобождает ресурсы,");
        System.out.println("    восстанавливает флаг (если не может пробросить исключение) и выходит.");
    }

    private static void shutdown(ExecutorService executor) throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
            executor.shutdownNow();
            executor.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS);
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
