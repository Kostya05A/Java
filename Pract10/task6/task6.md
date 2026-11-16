# Task 6 — Общий deadline для нескольких подзадач

Файлы: `Deadline.java`, `DeadlineRunner.java`, `StageTask.java`,
`StageOutcome.java`, `StageStatus.java`, `Task6Demo.java`.
Тест: `test/DeadlineRunnerTest.java`.

## Монотонный бюджет

`Deadline` хранит момент окончания, вычисленный через `System.nanoTime()`.
Это монотонные часы: изменение системного времени не сдвигает бюджет.

Перед каждой стадией `DeadlineRunner` вычисляет `remainingNanos()` от одного
общего дедлайна и передаёт остаток в `Future.get(remaining, NANOSECONDS)`.
Стадия не может выйти за общий бюджет.

## Отмена и ожидание

При `TimeoutException` выполняется `cancel(true)`, затем `DeadlineRunner`
дожидается cleanup через latch в `StageTask`. Следующие стадии не запускаются:
их результат уже не нужен. Так же обрабатывается ошибка выполнения, а при
прерывании самого координатора отменяются все запущенные задачи.

`Task6Demo` показывает три сценария:

1. последовательные стадии успевают в общий бюджет;
2. медленная стадия отменяется, оставшиеся пропускаются;
3. параллельные подзадачи делят один deadline, и при его исчерпании
   отменяются незавершённые.

## Structured concurrency

Preview API не используется. Проблема, которую решает structured concurrency:
подзадачи должны быть привязаны к области жизни родителя, чтобы при выходе,
ошибке или отмене все они были корректно отменены и дожданы, без «сирот» и
утечек. В демо это сделано вручную через `Deadline`, `Future.cancel(true)` и
latch завершения.

## Запуск

```bash
mvn -q -Dtest=DeadlineRunnerTest test
java -cp target/classes task6.Task6Demo
```
