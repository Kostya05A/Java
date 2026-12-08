# Мастерская по ремонту устройств

Spring Boot 4 приложение для приёма устройств в ремонт. Проект использует **JDK 25** (без preview-функций), **Maven**, **Spring Boot 4.0.10** и **JUnit Jupiter**.

Выбранный дополнительный модуль — **Файлы**: отчёт о загрузке мастерской выгружается в CSV-файл в кодировке UTF-8 через атомарную замену файла.

## Сборка, запуск и тесты

Требования:

- JDK 25
- Maven 3.9+

Проверьте, какой JDK использует Maven:

```bash
mvn -version
```

В выводе должна быть указана Java 25. Если по умолчанию используется другой JDK, перед командами сборки укажите путь к JDK 25:

```bash
export JAVA_HOME=/path/to/jdk-25
export PATH="$JAVA_HOME/bin:$PATH"
mvn -version
```

Сборка и запуск:

```bash
mvn clean verify
mvn spring-boot:run
```

Приложение запускается на `http://localhost:8080`.

Запуск собранного приложения:

```bash
mvn clean package
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar
```

Запуск только тестов:

```bash
mvn test
```

Команда `mvn verify` запускает все unit-, web-, интеграционные, конкурентные тесты и тесты выбранного модуля.

## Возможные проблемы при запуске

### `error: release version 25 not supported`

Maven использует JDK 21 или более старый. Проверьте:

```bash
mvn -version
```

В строке `Java version` должно быть `25`. Если это не так, задайте `JAVA_HOME` перед запуском:

```bash
export JAVA_HOME=/path/to/jdk-25
export PATH="$JAVA_HOME/bin:$PATH"
mvn -version
mvn clean verify
```

## Демонстрационные данные

Демоданные включены по умолчанию (`repair.demo-data.enabled: true`). При запуске приложение создаёт:

- мастеров `tech-1` (Alice) и `tech-2` (Bob);
- срочную заявку в статусе `IN_PROGRESS`, назначенную на `tech-1`;
- обычную заявку в статусе `READY`, назначенную на `tech-2`;
- обычную заявку в статусе `ISSUED`, назначенную на `tech-2`;
- срочную заявку в статусе `RECEIVED`, доступную для назначения.

Посмотреть все заявки:

```bash
curl http://localhost:8080/tickets
```

Отключить демоданные можно параметром `--repair.demo-data.enabled=false`.

## HTTP-сценарий от приёма до выдачи

Создание заявки:

```bash
curl -i -X POST http://localhost:8080/tickets \
  -H 'Content-Type: application/json' \
  -d '{"deviceName":"Laptop","issueDescription":"Does not boot","priority":"URGENT"}'
```

Ответ — `201 Created`, DTO заявки и заголовок `Location` вида `http://localhost:8080/tickets/<id>`.

Чтение заявки:

```bash
curl http://localhost:8080/tickets/<id>
```

Назначение мастера (переход `RECEIVED -> IN_PROGRESS`):

```bash
curl -i -X PATCH http://localhost:8080/tickets/<id>/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"IN_PROGRESS","technicianId":"tech-1"}'
```

Завершение ремонта (переход `IN_PROGRESS -> READY`):

```bash
curl -i -X PATCH http://localhost:8080/tickets/<id>/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"READY","resolution":"Power connector replaced"}'
```

Выдача устройства клиенту (переход `READY -> ISSUED`):

```bash
curl -i -X PATCH http://localhost:8080/tickets/<id>/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"ISSUED"}'
```

История заявки остаётся доступной через `GET /tickets/<id>` в любом статусе.

Список и фильтрация заявок:

```bash
curl 'http://localhost:8080/tickets?status=RECEIVED&priority=URGENT'
```

Очередь сортируется сначала по приоритету (`URGENT` раньше `NORMAL`), затем по времени приёма, затем по идентификатору.

## Отчёт о загрузке

```bash
curl http://localhost:8080/reports/workload
```

Ответ имеет вид:

```json
{
  "byStatus": {
    "RECEIVED": 1,
    "IN_PROGRESS": 1,
    "READY": 1,
    "ISSUED": 1
  },
  "overdueCount": 1
}
```

Заявка считается просроченной, если текущее время **строго позже** `repairDeadline` и её статус — `RECEIVED` или `IN_PROGRESS`.

## Пример отказа

Пропуск состояния `IN_PROGRESS`, например попытка перевести заявку из `RECEIVED` сразу в `READY`, возвращает `409 Conflict` в формате Problem Details:

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Cannot move ticket <id> from RECEIVED to READY",
  "instance": "/tickets/<id>/status",
  "code": "INVALID_TRANSITION"
}
```

Коды ошибок:

| HTTP | `code` | Ситуация |
|---|---|---|
| 400 | `INVALID_REQUEST` | некорректный JSON, неизвестное значение статуса или приоритета, отсутствующее либо пробельное обязательное текстовое поле, отсутствует поле, обязательное для нового статуса |
| 404 | `TICKET_NOT_FOUND` | неизвестная заявка |
| 404 | `TECHNICIAN_NOT_FOUND` | неизвестный мастер при назначении |
| 409 | `INVALID_TRANSITION` | пропущенный, повторный или обратный переход, в том числе проигравшее параллельное назначение |
| 500 | `REPORT_EXPORT_FAILED` | не удалось опубликовать CSV-отчёт |

## Настройка SLA и переопределение YAML

Файл `src/main/resources/application.yml` содержит:

```yaml
repair:
  sla:
    normal: 48h
    urgent: 8h
```

`SlaProperties` связывает эти значения с типом `Duration` и при запуске проверяет, что обе длительности заданы, положительны и что срочная длительность меньше обычной. Проверенные значения передаются прикладному сервису через фабричный метод `@Bean`.

Переопределение срочного SLA без пересборки:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--repair.sla.urgent=4h
```

или для собранного приложения:

```bash
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar --repair.sla.urgent=4h
```

Тогда новая срочная заявка получает срок `receivedAt + 4h`, а новая обычная — по-прежнему `receivedAt + 48h`.

Некорректная комбинация длительностей останавливает запуск:

```bash
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar --repair.sla.urgent=60h
```

Запуск завершается ошибкой, потому что срочная длительность не меньше обычной.

## Выбранный модуль: CSV-отчёт о загрузке

Точка выгрузки:

```bash
curl -X POST http://localhost:8080/reports/workload/export
```

Ответ содержит абсолютный путь опубликованного файла. Каталог задаётся в YAML:

```yaml
repair:
  report:
    directory: ./reports
```

Переопределить каталог при запуске можно параметром `--repair.report.directory=/some/directory`.

Экспортёр записывает `workload-report.csv` во временный файл в том же каталоге, а затем публикует его через `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)`. Если файловая система не поддерживает атомарное перемещение, выгрузка завершается ошибкой `REPORT_EXPORT_FAILED`. При неудачном обновлении ранее опубликованный отчёт остаётся доступным.

Формат CSV (UTF-8, разделитель — запятая, первая строка — заголовок):

```text
status,count
RECEIVED,1
IN_PROGRESS,1
READY,1
ISSUED,1
OVERDUE,1
```

- `status` — статус заявки; всегда присутствуют все четыре статуса, включая нулевые значения.
- `OVERDUE` — общее количество просроченных заявок.
- `count` — неотрицательное целое число.

## Архитектура

Зависимости направлены внутрь:

- `domain` — `Ticket`, `TicketStatus`, `Priority`, `Technician`, `RepairSla`, интерфейсы репозиториев и бизнес-исключения. Чистая Java, без Spring.
- `application` — `TicketService`, `ReportService`, `WorkloadReport`, правила валидации запросов. Использует доменные типы и интерфейсы репозиториев; тестируется без контейнера Spring.
- `adapter/in/web` — REST-контроллеры, HTTP DTO, `TicketMapper` (`@Component`) и `@RestControllerAdvice`, преобразующий исключения в Problem Details.
- `adapter/out/memory` — реализации `@Repository` с хранением в памяти.
- `adapter/out/csv` — CSV-форматтер, атомарный публикатор и экспортёр отчёта.
- `config` — Spring-конфигурация, бины `Clock` и прикладных сервисов, свойства из YAML, демоданные.

`RepairConfiguration` объявляет `Clock` и прикладные сервисы через фабричные методы `@Bean` с внедрением зависимостей через конструкторы и параметры методов.

### Правила переходов и атомарное назначение

Правила переходов реализованы в одном месте — в `Ticket.applyStatus(...)`. Заявка неизменяема; переход возвращает новую заявку.

Назначение мастера выполняется как атомарная операция сравнения и замены:

1. Сервис читает текущий снимок заявки.
2. `Ticket.applyStatus(IN_PROGRESS, ...)` проверяет допустимость перехода и создаёт обновлённую заявку.
3. Сервис проверяет существование мастера.
4. Вызывается `TicketRepository.replace(id, expected, updated)`. Реализация в памяти использует `ConcurrentHashMap.replace`, которая завершается успешно, только если сохранённое значение всё ещё равно ожидаемому снимку.

Если два запроса одновременно назначают разных мастеров на одну заявку, ровно один вызов `replace` завершается успешно. Проигравший получает `409 INVALID_TRANSITION`, а в заявке сохраняется мастер из успешного запроса.

## Зависимости

- `spring-boot-starter-webmvc` — REST-контроллеры Spring MVC, встроенный Tomcat и Jackson JSON.
- `spring-boot-starter-validation` — Jakarta Bean Validation для HTTP DTO и для проверки `@ConfigurationProperties` при запуске.
- `spring-boot-starter-test` — JUnit Jupiter, AssertJ, Mockito и поддержка Spring Test.
- `spring-boot-starter-webmvc-test` — `@WebMvcTest`, MockMvc и инфраструктура тестирования MVC для Spring Boot 4.
- `spring-boot-starter-restclient` — `RestTemplateBuilder`/`TestRestTemplate` для интеграционных тестов, выполняющих реальные HTTP-запросы на случайный порт.
- `spring-boot-maven-plugin` — сборка исполняемого jar-файла Spring Boot.
