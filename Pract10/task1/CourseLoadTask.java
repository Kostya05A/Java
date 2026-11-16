package task1;

import src.Course;
import src.CourseFactory;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class CourseLoadTask implements Callable<Course> {
    private final long courseId;
    private final long workMillis;
    private final LoadResource resource;
    private final CountDownLatch started = new CountDownLatch(1);
    private final CountDownLatch finished = new CountDownLatch(1);
    private final AtomicBoolean interrupted = new AtomicBoolean();
    private final AtomicBoolean interruptRestored = new AtomicBoolean();

    public CourseLoadTask(long courseId, long workMillis) {
        this.courseId = courseId;
        this.workMillis = workMillis;
        this.resource = new LoadResource("course-" + courseId + ".tmp");
    }

    @Override
    public Course call() {
        try {
            started.countDown();
            Thread.sleep(workMillis);
            return CourseFactory.create(courseId, "Course " + courseId, 24);
        } catch (InterruptedException e) {
            interrupted.set(true);
            Thread.currentThread().interrupt();
            interruptRestored.set(Thread.currentThread().isInterrupted());
            return null;
        } finally {
            resource.close();
            finished.countDown();
        }
    }

    public boolean awaitStarted(long timeout, TimeUnit unit) throws InterruptedException {
        return started.await(timeout, unit);
    }

    public boolean awaitFinished(long timeout, TimeUnit unit) throws InterruptedException {
        return finished.await(timeout, unit);
    }

    public boolean interrupted() {
        return interrupted.get();
    }

    public boolean interruptRestored() {
        return interruptRestored.get();
    }

    public LoadResource resource() {
        return resource;
    }
}
