package task2;

import src.Course;
import src.CourseFactory;

import java.util.List;
import java.util.Map;

public final class CourseCatalog {
    private final Map<Long, Course> courses = Map.of(
            1L, CourseFactory.create(1L, "Java Concurrency", 32, 6),
            2L, CourseFactory.create(2L, "Spring Boot", 24, 4),
            3L, CourseFactory.create(3L, "Databases", 20, 10),
            4L, CourseFactory.create(4L, "Algorithms", 40, 12),
            5L, CourseFactory.create(5L, "Cloud Basics", 16, 0));

    public Course loadCourse(long courseId) {
        pause(40);
        Course course = courses.get(courseId);
        if (course == null) {
            throw new IllegalArgumentException("Курс " + courseId + " не найден");
        }
        return course;
    }

    public UserProfile loadUser(String userId) {
        pause(60);
        return new UserProfile(userId, "Student " + userId);
    }

    public List<Enrollment> loadEnrollments(UserProfile user) {
        pause(80);
        return List.of(
                new Enrollment(user.id(), 1L, courses.get(1L).title()),
                new Enrollment(user.id(), 3L, courses.get(3L).title()),
                new Enrollment(user.id(), 4L, courses.get(4L).title()));
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Загрузка прервана", e);
        }
    }
}
