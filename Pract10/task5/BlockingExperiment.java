package task5;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class BlockingExperiment {
    private static final long SHUTDOWN_SECONDS = 5;
    private static final long TASK_TIMEOUT_SECONDS = 60;

    public ExperimentReport run(String label, int tasks, long waitMillis,
                                int platformPoolSize, boolean virtualThreads) throws Exception {
        long heapBefore = usedHeapBytes();
        AtomicInteger active = new AtomicInteger();
        AtomicInteger peakActive = new AtomicInteger();
        AtomicInteger created = new AtomicInteger();

        CountDownLatch start = new CountDownLatch(1);
        try (ResourceSampler sampler = new ResourceSampler()) {
            ExecutorService executor = virtualThreads
                    ? Executors.newThreadPerTaskExecutor(countingVirtualFactory(created))
                    : Executors.newFixedThreadPool(Math.max(1, platformPoolSize),
                            countingPlatformFactory(created));

            try {
                List<Future<?>> futures = new ArrayList<>(tasks);
                for (int i = 0; i < tasks; i++) {
                    futures.add(executor.submit(() -> {
                        start.await();
                        int nowActive = active.incrementAndGet();
                        peakActive.accumulateAndGet(nowActive, Math::max);
                        try {
                            // sleep здесь моделирует I/O-ожидание, а не CPU-работу.
                            Thread.sleep(waitMillis);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        } finally {
                            active.decrementAndGet();
                        }
                        return null;
                    }));
                }

                long startedAt = System.nanoTime();
                start.countDown();
                for (Future<?> future : futures) {
                    future.get(TASK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                }
                long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);

                return new ExperimentReport(label, tasks, waitMillis,
                        virtualThreads ? 0 : platformPoolSize, virtualThreads,
                        elapsedMillis, created.get(), sampler.baselinePlatformThreads(),
                        sampler.peakPlatformThreads(), peakActive.get(),
                        usedHeapBytes() - heapBefore);
            } finally {
                shutdown(executor);
            }
        } finally {
            start.countDown();
        }
    }

    private static ThreadFactory countingPlatformFactory(AtomicInteger created) {
        AtomicInteger sequence = new AtomicInteger();
        return runnable -> {
            created.incrementAndGet();
            Thread thread = new Thread(runnable, "platform-experiment-" + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }

    private static ThreadFactory countingVirtualFactory(AtomicInteger created) {
        ThreadFactory delegate = Thread.ofVirtual().name("virtual-experiment-", 0).factory();
        return runnable -> {
            created.incrementAndGet();
            return delegate.newThread(runnable);
        };
    }

    private static long usedHeapBytes() {
        Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }

    private static void shutdown(ExecutorService executor) throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
            executor.shutdownNow();
            executor.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS);
        }
    }
}
