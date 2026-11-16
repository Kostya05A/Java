package src;

import task1.Task1Demo;
import task2.Task2Demo;
import task3.Task3Demo;
import task4.Task4Demo;
import task5.Task5Demo;
import task6.Task6Demo;

public final class AllDemos {
    private AllDemos() {
    }

    public static void main(String[] args) throws Exception {
        run("Task 1 — Callable и Future", () -> Task1Demo.main(args));
        run("Task 2 — Последовательное преобразование", () -> Task2Demo.main(args));
        run("Task 3 — allOf с сохранением результатов", () -> Task3Demo.main(args));
        run("Task 4 — Правильный executor", () -> Task4Demo.main(args));
        run("Task 5 — Platform и virtual threads", () -> Task5Demo.main(args));
        run("Task 6 — Общий deadline", () -> Task6Demo.main(args));
    }

    private static void run(String title, Demo demo) throws Exception {
        System.out.println();
        System.out.println("");
        System.out.println(title);
        System.out.println("");
        demo.run();
    }

    @FunctionalInterface
    private interface Demo {
        void run() throws Exception;
    }
}
