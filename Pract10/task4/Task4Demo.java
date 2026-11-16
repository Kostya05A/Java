package task4;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class Task4Demo {
    private static final long SHUTDOWN_SECONDS = 5;

    private Task4Demo() {
    }

    public static void main(String[] args) throws Exception {
        int cores = Runtime.getRuntime().availableProcessors();
        System.out.println("Доступно ядер: " + cores);
        System.out.println();

        demonstrateStarvation();
        demonstrateProperSeparation(cores);
        compareBlockingStrategies();
        explain();
    }

    private static void demonstrateStarvation() throws Exception {
        System.out.println("1. Starvation: blocking-задачи занимают все потоки общего пула");
        int poolSize = 2;
        ExecutorService shared = Executors.newFixedThreadPool(
                poolSize, new NamedThreadFactory("shared-pool"));
        CountDownLatch blockersStarted = new CountDownLatch(poolSize);
        CountDownLatch releaseBlockers = new CountDownLatch(1);
        CountDownLatch cpuStarted = new CountDownLatch(1);

        try {
            for (int i = 0; i < poolSize; i++) {
                shared.execute(() -> {
                    blockersStarted.countDown();
                    try {
                        releaseBlockers.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            if (!blockersStarted.await(1, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Blocking-задачи не заняли пул");
            }

            long start = System.nanoTime();
            shared.execute(() -> {
                cpuStarted.countDown();
                CpuBoundWorkload.compute(250_000);
            });

            boolean startedImmediately = cpuStarted.await(250, TimeUnit.MILLISECONDS);
            long waitedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            System.out.println("   CPU-задача стартовала до освобождения потоков: "
                    + startedImmediately + ", ожидание=" + waitedMillis + " ms");
            if (!startedImmediately) {
                System.out.println("   Это starvation: в пуле нет свободного потока для CPU-работы.");
            }

            releaseBlockers.countDown();
            if (!cpuStarted.await(2, TimeUnit.SECONDS)) {
                throw new IllegalStateException("CPU-задача так и не стартовала");
            }
        } finally {
            releaseBlockers.countDown();
            shutdown(shared);
        }
        System.out.println();
    }

    private static void demonstrateProperSeparation(int cores) throws Exception {
        System.out.println("2. Раздельные исполнители: CPU-bound и blocking I/O");
        int cpuPoolSize = Math.max(1, cores);
        ExecutorService cpuPool = Executors.newFixedThreadPool(
                cpuPoolSize, new NamedThreadFactory("cpu"));
        ExecutorService ioPool = Executors.newVirtualThreadPerTaskExecutor();
        CountDownLatch ioStarted = new CountDownLatch(2);
        CountDownLatch releaseIo = new CountDownLatch(1);
        CountDownLatch cpuStarted = new CountDownLatch(1);

        try {
            for (int i = 0; i < 2; i++) {
                ioPool.execute(() -> {
                    ioStarted.countDown();
                    try {
                        releaseIo.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            if (!ioStarted.await(1, TimeUnit.SECONDS)) {
                throw new IllegalStateException("I/O-задачи не стартовали");
            }

            long start = System.nanoTime();
            cpuPool.execute(() -> {
                cpuStarted.countDown();
                CpuBoundWorkload.compute(250_000);
            });
            boolean startedImmediately = cpuStarted.await(250, TimeUnit.MILLISECONDS);
            long waitedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            System.out.println("   CPU-пул=" + cpuPoolSize + " (≈ ядра), I/O-пул="
                    + "virtual-thread-per-task");
            System.out.println("   CPU-задача стартовала сразу, несмотря на занятые I/O-задачи: "
                    + startedImmediately + " (ожидание " + waitedMillis + " ms)");

            releaseIo.countDown();
            if (!cpuStarted.await(2, TimeUnit.SECONDS)) {
                throw new IllegalStateException("CPU-задача не завершилась");
            }
        } finally {
            releaseIo.countDown();
            shutdown(cpuPool);
            shutdown(ioPool);
        }
        System.out.println();
    }

    private static void compareBlockingStrategies() throws Exception {
        System.out.println("3. Blocking-нагрузка: platform pool против virtual threads");
        int tasks = 120;
        long ioWaitMillis = 30;

        long platformMillis = runIoBatch("platform fixed(4)",
                Executors.newFixedThreadPool(4, new NamedThreadFactory("platform-io")),
                tasks, ioWaitMillis);
        long virtualMillis = runIoBatch("virtual-thread-per-task",
                Executors.newVirtualThreadPerTaskExecutor(), tasks, ioWaitMillis);

        System.out.println("   tasks=" + tasks + ", ожидание I/O=" + ioWaitMillis + " ms");
        System.out.printf("   platform fixed(4): %d ms%n", platformMillis);
        System.out.printf("   virtual threads:   %d ms%n", virtualMillis);
        System.out.println("   Наблюдение: virtual threads позволяют ждать всем задачам одновременно,");
        System.out.println("   не выделяя по platform-потоку на каждое ожидание.");
        System.out.println();
    }

    private static long runIoBatch(String label, ExecutorService executor,
                                   int tasks, long ioWaitMillis) throws Exception {
        long start = System.nanoTime();
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < tasks; i++) {
                futures.add(executor.submit(() -> BlockingIoWorkload.awaitIo(ioWaitMillis)));
            }
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } catch (ExecutionException e) {
            throw new IllegalStateException("Blocking-задача " + label + " завершилась ошибкой",
                    e.getCause());
        } finally {
            shutdown(executor);
        }
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }

    private static void explain() {
        System.out.println("Почему размеры и типы именно такие:");
        System.out.println("  - CPU-bound: newFixedThreadPool(cores). Больше потоков не ускорят");
        System.out.println("    вычисления, а добавят переключения контекста и конкуренцию за ядра.");
        System.out.println("  - Blocking I/O на platform-потоках: pool ≈ cores * (1 + wait/compute),");
        System.out.println("    потому что поток во время ожидания простаивает и мог бы обслужить другую задачу.");
        System.out.println("  - Virtual-thread-per-task: ожидание паркует виртуальный поток, а carrier-потоки");
        System.out.println("    освобождаются для другой работы. Это масштабирует ожидание, но не CPU:");
        System.out.println("    вычисления всё равно ограничены числом ядер и не становятся быстрее.");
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
