package task2;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

public final class Task2Demo {
    private Task2Demo() {
    }

    public static void main(String[] args) {
        List<StageTrace> cardTraces = new CopyOnWriteArrayList<>();
        List<StageTrace> enrollmentTraces = new CopyOnWriteArrayList<>();

        try (CourseCardPipeline pipeline = new CourseCardPipeline()) {
            System.out.println("1. Цепочка supplyAsync -> thenApply -> thenAccept");
            pipeline.publishCard(1L, cardTraces).join();
            printTraces(cardTraces);
            System.out.println("   Вызывающий поток дождался только join(), сами стадии шли асинхронно.");

            System.out.println();
            System.out.println("2. Загрузка пользователя и его записей через thenCompose");
            CompletableFuture<List<Enrollment>> flat =
                    pipeline.loadEnrollments("user-1", enrollmentTraces);
            List<Enrollment> enrollments = flat.join();
            printTraces(enrollmentTraces);
            System.out.println("   Результат: CompletableFuture<List<Enrollment>>, записей="
                    + enrollments.size());
            enrollments.forEach(e -> System.out.println("   - " + e.courseTitle()));

            System.out.println();
            System.out.println("3. thenApply вместо thenCompose дал бы вложенность");
            CompletableFuture<CompletableFuture<List<Enrollment>>> nested =
                    pipeline.nestedEnrollments("user-1");
            System.out.println("   Тип после thenApply: "
                    + nested.join().getClass().getSimpleName()
                    + " — нужно было бы вызывать join() дважды");
            List<Enrollment> nestedValue = nested.join().join();
            System.out.println("   thenCompose сразу разворачивает вложенный future, записей="
                    + nestedValue.size());

            explain();
        }
    }

    private static void printTraces(List<StageTrace> traces) {
        for (StageTrace trace : traces) {
            System.out.printf("   %-42s thread=%-20s %s%n",
                    trace.stage(), trace.threadName(), trace.executorNote());
        }
    }

    private static void explain() {
        System.out.println();
        System.out.println("Почему так:");
        System.out.println("  - supplyAsync без executor использует ForkJoinPool.commonPool();");
        System.out.println("    здесь executor передан явно, поэтому загрузка идёт в coursehub-io-*.");
        System.out.println("  - thenApply/thenAccept без суффикса Async выполняются в потоке,");
        System.out.println("    который завершил предыдущую стадию (или в вызывающем, если future уже готов).");
        System.out.println("  - thenApplyAsync/thenComposeAsync отправили бы стадию в указанный executor");
        System.out.println("    или в commonPool, добавив переключение потока.");
        System.out.println("  - thenApply возвращает значение и может дать CF<CF<T>>, если функция");
        System.out.println("    сама возвращает CompletableFuture. thenCompose «сплющивает» его в CF<T>.");
    }
}
