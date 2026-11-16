package task6;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

public final class Deadline {
    private final long budgetNanos;
    private final long deadlineNanos;

    private Deadline(long budgetNanos) {
        this.budgetNanos = budgetNanos;
        this.deadlineNanos = System.nanoTime() + budgetNanos;
    }

    public static Deadline after(Duration budget) {
        if (budget.isNegative() || budget.isZero()) {
            throw new IllegalArgumentException("Бюджет должен быть положительным");
        }
        return new Deadline(budget.toNanos());
    }

    public long budgetNanos() {
        return budgetNanos;
    }

    public long remainingNanos() {
        return deadlineNanos - System.nanoTime();
    }

    public long remainingMillis() {
        return TimeUnit.NANOSECONDS.toMillis(Math.max(0, remainingNanos()));
    }

    public boolean expired() {
        return remainingNanos() <= 0;
    }
}
