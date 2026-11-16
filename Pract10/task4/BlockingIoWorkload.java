package task4;

public final class BlockingIoWorkload {
    private BlockingIoWorkload() {
    }

    public static void awaitIo(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Ожидание I/O прервано", e);
        }
    }
}
