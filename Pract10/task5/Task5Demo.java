package task5;

public final class Task5Demo {
    private Task5Demo() {
    }

    public static void main(String[] args) throws Exception {
        int tasks = 200;
        long waitMillis = 50;
        int platformPoolSize = 4;

        System.out.println("Учебное наблюдение, а не полноценный benchmark");
        System.out.println("Один прогон без прогрева; результат зависит от JVM, ОС и контейнера.");
        System.out.println("sleep моделирует только I/O-ожидание; CPU-работа так не измеряется.");
        System.out.println();

        BlockingExperiment experiment = new BlockingExperiment();
        ExperimentReport platform = experiment.run(
                "platform fixed pool", tasks, waitMillis, platformPoolSize, false);
        ExperimentReport virtual = experiment.run(
                "virtual thread per task", tasks, waitMillis, platformPoolSize, true);

        print(platform);
        print(virtual);
        compare(platform, virtual);
        explain();
    }

    private static void print(ExperimentReport report) {
        System.out.println(report.label() + ":");
        System.out.println("   tasks=" + report.tasks()
                + ", wait=" + report.waitMillis() + " ms"
                + ", pool=" + (report.virtualThreads() ? "virtual" : report.poolSize()));
        System.out.println("   elapsed=" + report.elapsedMillis() + " ms");
        System.out.println("   created threads=" + report.createdThreads()
                + ", baseline platform threads=" + report.baselinePlatformThreads()
                + ", peak platform threads=" + report.peakPlatformThreads()
                + " (extra=" + report.extraPlatformThreads() + ")");
        System.out.println("   peak concurrent blocked tasks=" + report.peakConcurrentTasks());
        System.out.println("   heap delta ≈ " + report.heapDeltaBytes() + " bytes");
        System.out.println();
    }

    private static void compare(ExperimentReport platform, ExperimentReport virtual) {
        System.out.println("Сравнение:");
        System.out.println("  - platform pool ограничил одновременное ожидание "
                + platform.poolSize() + " задачами; остальные ждали в очереди.");
        System.out.println("  - virtual threads дали одновременно ждать "
                + virtual.peakConcurrentTasks() + " задачам при небольшом числе carrier-потоков.");
        System.out.println("  - ускорение получено за счёт масштабирования ожидания,");
        System.out.println("    а не за счёт более быстрых вычислений.");
        System.out.println();
    }

    private static void explain() {
        System.out.println("Как читать наблюдение:");
        System.out.println("  - elapsed измерен монотонными System.nanoTime(), но это не benchmark:");
        System.out.println("    нет warmup, повторов, доверительных интервалов и контроля окружения.");
        System.out.println("  - peak platform threads снят ThreadMXBean сэмплером каждые 2 ms;");
        System.out.println("    для virtual threads основная память тратится на объекты виртуальных потоков.");
        System.out.println("  - heap delta включает очереди и результаты и может быть отрицательным из-за GC;");
        System.out.println("    это грубая оценка ресурсов, а не точное измерение.");
        System.out.println("  - Virtual threads дешёвы для блокирующих задач, потому что ожидание паркует");
        System.out.println("    виртуальный поток и освобождает carrier. CPU-bound код они не ускоряют:");
        System.out.println("    число ядер остаётся прежним, а планировщик не создаёт дополнительные ядра.");
    }
}
