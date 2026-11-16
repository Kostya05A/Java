package task3;

import src.Course;

public sealed interface LoadResult permits LoadResult.Success, LoadResult.Failure {
    record Success(Course course) implements LoadResult {
    }

    record Failure(LoadFailure failure) implements LoadResult {
    }
}
