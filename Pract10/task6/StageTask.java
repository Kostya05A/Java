package task6;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class StageTask implements Callable<String> {
    private final String name;
    private final long workMillis;
    private final CountDownLatch finished = new CountDownLatch(1);
    private final AtomicBoolean interrupted = new AtomicBoolean();
    private final AtomicBoolean cleanupDone = new AtomicBoolean();
    private final AtomicLong startedAtNanos = new AtomicLong();
    private final AtomicLong finishedAtNanos = new AtomicLong();

    public StageTask(String name, long workMillis) {
        this.name = name;
        this.workMillis = workMillis;
    }

    public String name() {
        return name;
    }

    public long workMillis() {
        return workMillis;
    }

    public boolean interrupted() {
        return interrupted.get();
    }

    public boolean cleanupDone() {
        return cleanupDone.get();
    }

    public long elapsedMillis() {
        long started = startedAtNanos.get();
        long finished = finishedAtNanos.get();
        if (started == 0 || finished == 0) {
            return 0;
        }
        return TimeUnit.NANOSECONDS.toMillis(finished - started);
    }

    public boolean awaitFinished(Duration timeout) {
        try {
            return finished.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public String call() {
        startedAtNanos.set(System.nanoTime());
        try {
            Thread.sleep(workMillis);
            return name + " завершена";
        } catch (InterruptedException e) {
            interrupted.set(true);
            Thread.currentThread().interrupt();
            return name + " прервана";
        } finally {
            cleanupDone.set(true);
            finishedAtNanos.set(System.nanoTime());
            finished.countDown();
        }
    }
}
