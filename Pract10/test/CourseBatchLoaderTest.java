package task3;

import org.junit.jupiter.api.Test;
import src.Course;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CourseBatchLoaderTest {

    @Test
    void partialPolicyPreservesOrderAndCollectsFailures() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            CourseBatchLoader loader = new CourseBatchLoader(executor, 10);
            BatchOutcome outcome = loader.loadPartial(List.of(1L, 2L, 7L, 3L));

            assertEquals(4, outcome.results().size());
            assertEquals(List.of(1L, 2L, 7L, 3L),
                    outcome.results().stream().map(result -> {
                        if (result instanceof LoadResult.Success success) {
                            return success.course().id();
                        }
                        return ((LoadResult.Failure) result).failure().courseId();
                    }).toList());

            List<Course> courses = outcome.courses();
            assertEquals(List.of(1L, 2L, 3L),
                    courses.stream().map(Course::id).toList());
            assertEquals(1, outcome.failures().size());
            assertEquals(7L, outcome.failures().get(0).courseId());
            assertInstanceOf(LoadResult.Failure.class, outcome.results().get(2));
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(1, TimeUnit.SECONDS);
        }
    }

    @Test
    void failFastStopsAtFirstFailure() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            CourseBatchLoader loader = new CourseBatchLoader(executor, 10);
            BatchLoadException error = assertThrows(BatchLoadException.class,
                    () -> loader.loadFailFast(List.of(1L, 2L, 7L, 3L)));
            assertEquals(7L, error.failure().courseId());
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(1, TimeUnit.SECONDS);
        }
    }
}
