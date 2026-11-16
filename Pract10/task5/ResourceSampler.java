package task5;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class ResourceSampler implements AutoCloseable {
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicInteger peakPlatformThreads = new AtomicInteger();
    private final int baselinePlatformThreads;
    private final Thread sampler;

    public ResourceSampler() {
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        this.baselinePlatformThreads = bean.getThreadCount();
        this.peakPlatformThreads.set(baselinePlatformThreads);
        this.sampler = new Thread(() -> {
            while (running.get()) {
                peakPlatformThreads.accumulateAndGet(bean.getThreadCount(), Math::max);
                try {
                    Thread.sleep(2);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }, "thread-resource-sampler");
        this.sampler.setDaemon(true);
        this.sampler.start();
    }

    public int baselinePlatformThreads() {
        return baselinePlatformThreads;
    }

    public int peakPlatformThreads() {
        return peakPlatformThreads.get();
    }

    @Override
    public void close() {
        running.set(false);
        sampler.interrupt();
        try {
            sampler.join(1_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
