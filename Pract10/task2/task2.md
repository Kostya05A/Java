# Task 2 — Последовательное преобразование CompletableFuture

Файлы: `CourseCardPipeline.java`, `Task2Demo.java`,
`CourseCard.java`, `Enrollment.java`, `UserProfile.java`,
`StageTrace.java`, `CourseCatalog.java`.
Тест: `test/CourseCardPipelineTest.java`.

## Цепочка стадий

`publishCard` строит цепочку:

1. `supplyAsync(..., ioExecutor)` загружает курс в потоке `coursehub-io-*`;
2. `thenApply` строит `CourseCard`;
3. `thenAccept` публикует карточку.

`thenApply` и `thenAccept` без суффикса `Async` выполняются в том потоке,
который завершил предыдущую стадию (или в вызывающем, если future уже готов).
Здесь все три стадии идут в `coursehub-io-*`. `thenApplyAsync` / `thenAcceptAsync`
отправили бы стадию в указанный executor или в `ForkJoinPool.commonPool()`.

## thenApply и thenCompose

`thenApply` — обычное преобразование значения. Если функция сама возвращает
`CompletableFuture`, получится `CompletableFuture<CompletableFuture<T>>`.
`thenCompose` «сплющивает» результат: функция возвращает future, а итогом
является `CompletableFuture<T>`. Поэтому загрузка пользователя и его записей
оформлена как `thenCompose` и даёт плоский `CompletableFuture<List<Enrollment>>`.

## Запуск

```bash
mvn -q -Dtest=CourseCardPipelineTest test
java -cp target/classes task2.Task2Demo
```
