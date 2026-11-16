package task3;

public final class BatchLoadException extends RuntimeException {
    private final LoadFailure failure;

    public BatchLoadException(LoadFailure failure, Throwable cause) {
        super("Не удалось загрузить курс " + failure.courseId() + ": " + failure.message(), cause);
        this.failure = failure;
    }

    public LoadFailure failure() {
        return failure;
    }
}
