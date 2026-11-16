package task5;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockingExperimentTest {

    @Test
    void virtualThreadsScaleWaitingBetterThanSmallPlatformPool() throws Exception {
        int tasks = 40;
        long waitMillis = 20;
        BlockingExperiment experiment = new BlockingExperiment();

        ExperimentReport platform = experiment.run("platform", tasks, waitMillis, 2, false);
        ExperimentReport virtual = experiment.run("virtual", tasks, waitMillis, 2, true);

        assertEquals(tasks, platform.tasks());
        assertEquals(tasks, virtual.tasks());
        assertTrue(platform.peakConcurrentTasks() <= 2);
        assertTrue(virtual.peakConcurrentTasks() >= tasks / 2);
        assertTrue(virtual.elapsedMillis() < platform.elapsedMillis());
    }
}
