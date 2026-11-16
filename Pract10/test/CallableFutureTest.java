package task1;

import org.junit.jupiter.api.Test;
import src.Course;
import src.CourseFactory;

import java.io.IOException;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CallableFutureTest {

    @Test
    void callableReturnsValueAndCheckedExceptionBecomesExecutionException() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Course> ok = executor.submit(
                    () -> CourseFactory.create(1L, "Java", 20));
            assertEquals("Java", ok.get(1, TimeUnit.SECONDS).title());

            Callable<Object> failing = () -> {
                throw new IOException("boom");
            };
            Future<Object> failed = executor.submit(failing);
            ExecutionException error = assertThrows(ExecutionException.class,
                    () -> failed.get(1, TimeUnit.SECONDS));
            assertInstanceOf(IOException.class, error.getCause());
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(1, TimeUnit.SECONDS);
        }
    }

    @Test
    void cancelledTaskSeesInterruptRestoresFlagAndClosesResource() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            CourseLoadTask task = new CourseLoadTask(11L, 5_000);
            Future<Course> future = executor.submit(task);
            assertTrue(task.awaitStarted(1, TimeUnit.SECONDS));

            assertTrue(future.cancel(true));
            assertTrue(task.awaitFinished(1, TimeUnit.SECONDS));

            assertTrue(task.interrupted());
            assertTrue(task.interruptRestored());
            assertTrue(task.resource().isClosed());
            assertThrows(CancellationException.class, () -> future.get());
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(1, TimeUnit.SECONDS);
        }
    }
}
