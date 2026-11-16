# Task 5 — Platform и virtual threads: учебный эксперимент

Файлы: `BlockingExperiment.java`, `ResourceSampler.java`,
`ExperimentReport.java`, `Task5Demo.java`.
Тест: `test/BlockingExperimentTest.java`.

## Эксперимент

`BlockingExperiment` запускает одинаковый набор блокирующих задач двумя способами:

- platform fixed pool с небольшим числом потоков;
- virtual-thread-per-task executor.

Все задачи одновременно стартуют по `CountDownLatch` и ждут заданное время.
Замеряется:

- `elapsedMillis` по монотонным `System.nanoTime()`;
- число созданных потоков;
- пик platform-потоков через `ThreadMXBean` (сэмплер каждые 2 ms);
- пик одновременно ожидающих задач;
- приблизительная дельта heap.

`sleep` используется только как модель I/O-ожидания. Это не модель CPU-работы:
CPU-bound код должен реально вычислять, иначе замер теряет смысл.

## Наблюдение, а не benchmark

Это один прогон без warmup, повторов, доверительных интервалов и контроля
окружения. Результат зависит от JVM, ОС, контейнера и фоновых процессов.
Heap delta включает очереди и результаты, может быть отрицательной из-за GC и
служит только грубой оценкой.

Наблюдение показывает: virtual threads позволяют сотням задач одновременно
ожидать при небольшом числе carrier-потоков, а platform pool ограничен
размером пула. Ускорение здесь — масштабирование ожидания, а не ускорение CPU.

## Запуск

```bash
mvn -q -Dtest=BlockingExperimentTest test
java -cp target/classes task5.Task5Demo
```
