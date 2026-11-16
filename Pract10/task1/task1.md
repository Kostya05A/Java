# Task 1 — Callable, Future и отмена

Файлы: `Task1Demo.java`, `CourseLoadTask.java`,
`LoadResource.java`. Тест: `test/CallableFutureTest.java`.

## Runnable и Callable

`Runnable.run()` ничего не возвращает и не может пробросить checked exception:
ошибку нужно обработать внутри или обернуть в unchecked. `Callable<T>.call()`
возвращает значение и может бросить исключение. В демо `Future<Course>` даёт
результат, а checked `IOException` из `Callable` приходит вызывающему как
`ExecutionException` с исходной причиной в `getCause()`.

## Timeout и ошибка вычисления

`Future.get(timeout, unit)` ограничивает ожидание. `TimeoutException` означает,
что вычисление ещё идёт и не уложилось в бюджет; `ExecutionException` означает,
что вычисление завершилось ошибкой. После timeout нельзя повторять `get()` без
нового бюджета времени: это снова заблокирует вызывающего. В демо после timeout
задача отменяется через `cancel(true)`.

## Отмена и interrupt

`cancel(true)` посылает interruption. Это запрос, а не принудительное убийство:
задача должна реагировать на флаг или на `InterruptedException` в блокирующих
операциях. Если interrupt не обрабатывать, поток продолжит работу; безопасно
«убить» поток нельзя, потому что общие данные останутся в несогласованном
состоянии.

`CourseLoadTask` при прерывании:

- фиксирует interrupt;
- закрывает `LoadResource` в `finally`;
- восстанавливает флаг через `Thread.currentThread().interrupt()`;
- завершает работу, после чего latch подтверждает cleanup.

## Запуск

```bash
mvn -q -Dtest=CallableFutureTest test
java -cp target/classes task1.Task1Demo
```
