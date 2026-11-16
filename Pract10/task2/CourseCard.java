package task2;

import src.Course;

public record CourseCard(long courseId, String title, int durationHours, int completedHours) {
    public static CourseCard from(Course course) {
        return new CourseCard(course.id(), course.title(),
                course.durationHours(), course.completedHours());
    }

    public String formatted() {
        return "CourseCard[%d] %s — %d/%d ч".formatted(
                courseId, title, completedHours, durationHours);
    }
}
