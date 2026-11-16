# Task 4 — Правильный executor: CPU и blocking I/O

Файлы: `Task4Demo.java`, `CpuBoundWorkload.java`,
`BlockingIoWorkload.java`.
Тест: `test/ExecutorSeparationTest.java`.

## Starvation

Демо занимает все потоки общего пула blocking-задачами, которые ждут latch.
После этого CPU-задача ставится в очередь и не может стартовать, пока не
освободится platform-поток. Это starvation из-за смешивания CPU-bound и
blocking-работы в одном маленьком пуле.

## Раздельные исполнители

- CPU-bound: `Executors.newFixedThreadPool(cores)`. Больше ядер всё равно нет,
  а лишние потоки добавляют переключения контекста и конкуренцию.
- Blocking I/O: `Executors.newVirtualThreadPerTaskExecutor()`. Ожидание паркует
  виртуальный поток и освобождает carrier-поток.
- Для platform-потоков ориентир для blocking-нагрузки:
  `threads ≈ cores * (1 + wait/compute)`.

В демо CPU-задача стартует сразу, хотя I/O-задачи продолжают ждать в отдельном
virtual-thread executor. Blocking-операции переписаны на executor с виртуальным
потоком на задачу, обработка исключений остаётся обычной (`try/finally`,
`ExecutionException`).

## Почему virtual threads не ускоряют CPU

Virtual threads снижают стоимость ожидания: заблокированный виртуальный поток
не занимает platform-поток. Но вычисления по-прежнему выполняются на ограниченном
числе ядер. CPU-bound задачи не становятся быстрее от увеличения числа потоков.

`sleep` в `BlockingIoWorkload` моделирует именно I/O-ожидание, а не CPU-работу.
CPU-нагрузка в `CpuBoundWorkload` — реальный цикл вычислений.

## Запуск

```bash
mvn -q -Dtest=ExecutorSeparationTest test
java -cp target/classes task4.Task4Demo
```
