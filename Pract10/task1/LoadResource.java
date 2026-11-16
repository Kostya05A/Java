package task1;

import java.util.concurrent.atomic.AtomicBoolean;

public final class LoadResource implements AutoCloseable {
    private final String name;
    private final AtomicBoolean closed = new AtomicBoolean();

    public LoadResource(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }

    public boolean isClosed() {
        return closed.get();
    }

    @Override
    public void close() {
        closed.compareAndSet(false, true);
    }
}
