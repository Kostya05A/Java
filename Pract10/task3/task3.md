# Task 3 — allOf и две политики обработки ошибок

Файлы: `CourseBatchLoader.java`, `Task3Demo.java`,
`BatchOutcome.java`, `LoadResult.java`, `LoadFailure.java`,
`BatchLoadException.java`.
Тест: `test/CourseBatchLoaderTest.java`.

## Сохранение результатов

`CompletableFuture.allOf` только ждёт завершения всех future и не возвращает
значения. Чтобы не потерять порядок и типизацию, future создаются в порядке
входных ID, а после `allOf` результаты забираются из этого же списка:

```java
List<CompletableFuture<Course>> futures = ...;
CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
List<Course> ordered = futures.stream().map(CompletableFuture::join).toList();
```

Порядок не зависит от того, какая задача завершилась первой.

## Частичная политика

`loadPartial` через `handle()` превращает успех в `LoadResult.Success`, а ошибку
в `LoadResult.Failure` с ID курса и сообщением. После `allOf` возвращается
`BatchOutcome` со всеми результатами в исходном порядке, включая успехи и
перечень ошибок.

## Fail-fast политика

`loadFailFast` завершает aggregate-исключением при первой ошибке и отменяет
остальные `CompletableFuture`. Это fail-fast по смыслу батча. Важно:
`CompletableFuture.cancel(true)` не прерывает поток, уже выполняющий
`supplyAsync`; задача может доработать, но её результат больше не нужен.

## Запуск

```bash
mvn -q -Dtest=CourseBatchLoaderTest test
java -cp target/classes task3.Task3Demo
```
