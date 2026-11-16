package task3;

import src.Course;

import java.util.ArrayList;
import java.util.List;

public record BatchOutcome(List<LoadResult> results) {
    public BatchOutcome {
        results = List.copyOf(results);
    }

    public List<Course> courses() {
        List<Course> courses = new ArrayList<>();
        for (LoadResult result : results) {
            if (result instanceof LoadResult.Success success) {
                courses.add(success.course());
            }
        }
        return List.copyOf(courses);
    }

    public List<LoadFailure> failures() {
        List<LoadFailure> failures = new ArrayList<>();
        for (LoadResult result : results) {
            if (result instanceof LoadResult.Failure failure) {
                failures.add(failure.failure());
            }
        }
        return List.copyOf(failures);
    }
}
