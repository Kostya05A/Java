package task2;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourseCardPipelineTest {

    @Test
    void cardStagesRunOnIoExecutorAndEnrollmentsAreFlat() {
        List<StageTrace> cardTraces = new CopyOnWriteArrayList<>();
        List<StageTrace> enrollmentTraces = new CopyOnWriteArrayList<>();

        try (CourseCardPipeline pipeline = new CourseCardPipeline()) {
            pipeline.publishCard(1L, cardTraces).join();

            assertEquals(3, cardTraces.size());
            assertTrue(cardTraces.stream()
                    .allMatch(trace -> trace.threadName().startsWith("coursehub-io-")));

            List<Enrollment> enrollments =
                    pipeline.loadEnrollments("user-1", enrollmentTraces).join();
            assertEquals(3, enrollments.size());
            assertTrue(enrollmentTraces.stream()
                    .anyMatch(trace -> trace.threadName().startsWith("coursehub-enroll-")));
        }
    }
}
