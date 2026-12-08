# Help: работа приложения и техническая часть

Этот файл объясняет, как устроено приложение мастерской, как проходят запросы, где находятся бизнес-правила и как проверять работу проекта.

## 1. Назначение приложения

Приложение принимает устройства в ремонт и ведёт заявки по жизненному циклу:

```text
RECEIVED -> IN_PROGRESS -> READY -> ISSUED
```

- `RECEIVED` — устройство принято, мастер ещё не назначен.
- `IN_PROGRESS` — мастер назначен, ремонт идёт.
- `READY` — ремонт завершён, указано описание выполненных работ.
- `ISSUED` — устройство выдано клиенту.

Дополнительно приложение:

- хранит мастеров и позволяет назначать их на заявки;
- фильтрует и сортирует очередь заявок;
- считает загрузку мастерской по статусам;
- определяет просроченные заявки;
- выгружает отчёт о загрузке в CSV-файл.

## 2. Быстрый старт

Требования:

- JDK 25;
- Maven 3.9+ (проект также собирается системным Maven 3.8.7 при условии, что Maven запущен на JDK 25).

Проверка JDK:

```bash
mvn -version
```

В выводе должно быть `Java version: 25...`.

Сборка и тесты:

```bash
mvn clean verify
```

Запуск:

```bash
mvn spring-boot:run
```

Или запуск собранного jar:

```bash
mvn clean package
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar
```

Приложение по умолчанию слушает `http://localhost:8080`.

## 3. Демонстрационные данные

Демоданные включаются свойством:

```yaml
repair:
  demo-data:
    enabled: true
```

При старте создаются:

- мастера `tech-1` (Alice) и `tech-2` (Bob);
- срочная заявка `IN_PROGRESS`, назначенная на `tech-1`;
- обычная заявка `READY`, назначенная на `tech-2`;
- обычная заявка `ISSUED`, назначенная на `tech-2`;
- срочная заявка `RECEIVED`, доступная для назначения.

Посмотреть заявки:

```bash
curl http://localhost:8080/tickets
```

Отключить демоданные:

```bash
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar --repair.demo-data.enabled=false
```

## 4. HTTP API

### 4.1. Создание заявки

```http
POST /tickets
Content-Type: application/json

{
  "deviceName": "Laptop",
  "issueDescription": "Does not boot",
  "priority": "URGENT"
}
```

`priority` необязателен. Если он не указан, используется `NORMAL`.

Ответ:

- `201 Created`;
- DTO заявки в теле;
- заголовок `Location` с адресом `GET /tickets/{id}`.

Пример:

```bash
curl -i -X POST http://localhost:8080/tickets \
  -H 'Content-Type: application/json' \
  -d '{"deviceName":"Laptop","issueDescription":"Does not boot","priority":"URGENT"}'
```

### 4.2. Чтение заявки

```http
GET /tickets/{id}
```

Возвращает `200` и все поля заявки, включая `repairDeadline`, в любом статусе.

### 4.3. Список и фильтрация

```http
GET /tickets?status=RECEIVED&priority=URGENT
```

Оба фильтра необязательны и применяются совместно.

Сортировка:

1. `URGENT` раньше `NORMAL`;
2. затем по `receivedAt` от раннего к позднему;
3. при равенстве — по `id` по возрастанию.

### 4.4. Смена статуса

```http
PATCH /tickets/{id}/status
Content-Type: application/json
```

Назначение мастера:

```json
{
  "status": "IN_PROGRESS",
  "technicianId": "tech-1"
}
```

Завершение ремонта:

```json
{
  "status": "READY",
  "resolution": "Power connector replaced"
}
```

Выдача устройства:

```json
{
  "status": "ISSUED"
}
```

Правила:

- для `IN_PROGRESS` обязателен непустой `technicianId`;
- для `READY` обязательно непустое `resolution`;
- для `ISSUED` дополнительных данных не нужно;
- переход возможен только на следующий статус;
- пропуск, повтор и обратный переход запрещены.

### 4.5. Отчёт о загрузке

```http
GET /reports/workload
```

Пример ответа:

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

`byStatus` всегда содержит все четыре статуса, включая нулевые значения. `overdueCount` — количество просроченных заявок.

### 4.6. Выгрузка отчёта в CSV

```http
POST /reports/workload/export
```

Ответ содержит абсолютный путь опубликованного файла:

```json
{
  "file": "/home/user/project/reports/workload-report.csv"
}
```

Файл по умолчанию: `./reports/workload-report.csv`.

## 5. Ошибки и Problem Details

Ошибки возвращаются в формате Problem Details с полем `code`.

Пример:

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

Коды:

| HTTP | `code` | Когда возникает |
|---|---|---|
| 400 | `INVALID_REQUEST` | некорректный JSON, неизвестный enum, пустое обязательное поле, отсутствует поле, нужное для нового статуса |
| 404 | `TICKET_NOT_FOUND` | заявка не найдена |
| 404 | `TECHNICIAN_NOT_FOUND` | мастер не найден при назначении |
| 409 | `INVALID_TRANSITION` | недопустимый переход или проигранное параллельное назначение |
| 500 | `REPORT_EXPORT_FAILED` | не удалось записать или атомарно опубликовать CSV |

Порядок проверок при смене статуса:

1. валидация тела запроса;
2. существование заявки;
3. допустимость перехода;
4. существование мастера, если он нужен;
5. атомарное сохранение результата.

## 6. Техническая архитектура

Проект построен по принципу «луковой» архитектуры: зависимости направлены внутрь, к домену и прикладным сценариям.

```text
com.example.repair
├── domain
├── application
├── adapter
│   ├── in/web
│   └── out
│       ├── memory
│       └── csv
└── config
```

### 6.1. `domain`

Содержит предметную модель и порты репозиториев, не зависит от Spring.

Основные типы:

- `Ticket` — неизменяемая заявка;
- `TicketStatus` — статусы;
- `Priority` — приоритеты;
- `Technician` — мастер;
- `RepairSla` — правила расчёта срока ремонта;
- `TicketRepository`, `TechnicianRepository` — интерфейсы хранения;
- бизнес-исключения: `InvalidRequestException`, `InvalidTransitionException`, `TicketNotFoundException`, `TechnicianNotFoundException`.

Правила переходов находятся в `Ticket.applyStatus(...)`. Это единственное место, где реализована логика допустимых переходов.

Расчёт срока ремонта находится в `RepairSla.deadlineFor(...)`. Это единственное место, где вычисляется `repairDeadline`.

### 6.2. `application`

Прикладные сценарии:

- `TicketService` — создание, чтение, фильтрация и смена статуса;
- `ReportService` — отчёт о загрузке;
- `TicketRequestRules` — общие правила валидации запросов;
- `WorkloadReport` — модель отчёта.

Классы этого слоя не имеют Spring-аннотаций. Они получают зависимости через конструктор и тестируются без контейнера Spring.

### 6.3. `adapter/in/web`

HTTP-слой:

- `TicketController` — REST-контроллер заявок;
- `ReportController` — отчёт и CSV-выгрузка;
- `CreateTicketRequest`, `ChangeStatusRequest` — HTTP DTO запросов;
- `TicketResponse` — общий HTTP DTO заявки;
- `TicketMapper` — преобразование доменной заявки в DTO;
- `ApiExceptionHandler` — преобразование исключений в Problem Details.

### 6.4. `adapter/out`

Адаптеры хранения и выгрузки:

- `InMemoryTicketRepository`;
- `InMemoryTechnicianRepository`;
- `CsvWorkloadReportExporter`;
- `DefaultCsvReportFormatter`;
- `AtomicReportPublisher`.

Репозитории в памяти используют `ConcurrentHashMap`, поэтому безопасны при конкурентных запросах.

### 6.5. `config`

Конфигурация Spring:

- `RepairConfiguration` — бины `Clock`, `RepairSla`, `TicketService`, `ReportService`;
- `SlaProperties` — привязка `repair.sla.*`;
- `ReportProperties` — привязка каталога отчётов;
- `DemoDataInitializer` — демонстрационные данные.

## 7. Путь HTTP-запроса

Пример смены статуса:

```text
HTTP PATCH /tickets/{id}/status
        |
        v
TicketController.changeStatus(...)
        |
        v
TicketRequestRules.validateStatusChange(...)
        |
        v
TicketService.changeStatus(...)
        |
        +--> ticketRepository.findById(...)
        |
        +--> Ticket.applyStatus(...)
        |
        +--> technicianRepository.findById(...)   // только для IN_PROGRESS
        |
        +--> ticketRepository.replace(...)        // атомарная замена
        |
        v
TicketMapper.toResponse(...)
        |
        v
HTTP 200 + TicketResponse
```

Ошибки на любом шаге перехватывает `ApiExceptionHandler` и возвращает Problem Details.

## 8. Модель заявки

Заявка `Ticket` — неизменяемый `record` с полями:

- `id`;
- `deviceName`;
- `issueDescription`;
- `priority`;
- `status`;
- `receivedAt`;
- `repairDeadline`;
- `technicianId`;
- `resolution`.

Инварианты:

- `deviceName` и `issueDescription` не пустые;
- для всех статусов, кроме `RECEIVED`, нужен `technicianId`;
- для `READY` и `ISSUED` нужно `resolution`;
- `repairDeadline` вычисляется при создании и больше не меняется.

### Просрочка

Заявка просрочена, если одновременно:

- статус `RECEIVED` или `IN_PROGRESS`;
- текущее время строго позже `repairDeadline`.

Ровно в момент срока заявка ещё не просрочена.

## 9. Атомарность назначения мастера

Назначение мастера — конкурентная операция. Два запроса могут одновременно попытаться назначить разных мастеров на одну заявку. Требуется ровно один успех.

Механизм:

1. сервис читает текущий снимок заявки;
2. домен проверяет допустимость перехода и создаёт новую заявку;
3. сервис проверяет существование мастера;
4. вызывается `TicketRepository.replace(id, expected, updated)`.

В реализации в памяти:

```java
tickets.replace(id, expected, updated)
```

`ConcurrentHashMap.replace` атомарно проверяет, что сохранённое значение всё ещё равно `expected`, и только тогда заменяет его на `updated`.

Итог:

- первый запрос успешно заменяет заявку;
- второй получает `false` от `replace`;
- сервис выбрасывает `InvalidTransitionException`;
- клиент получает `409 INVALID_TRANSITION`;
- в заявке остаётся мастер из успешного запроса.

## 10. Конфигурация SLA

`application.yml`:

```yaml
repair:
  sla:
    normal: 48h
    urgent: 8h
```

`SlaProperties`:

- связывает значения с типом `Duration`;
- проверяет, что обе длительности заданы;
- проверяет, что обе положительны;
- проверяет, что `urgent` меньше `normal`.

При некорректной конфигурации приложение не стартует.

Переопределение без пересборки:

```bash
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar --repair.sla.urgent=4h
```

Или:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--repair.sla.urgent=4h
```

После этого новая срочная заявка получает срок `receivedAt + 4h`, обычная — `receivedAt + 48h`.

Проверка отказа:

```bash
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar --repair.sla.urgent=60h
```

Приложение должно завершиться с ошибкой конфигурации.

## 11. CSV-модуль

Каталог задаётся в YAML:

```yaml
repair:
  report:
    directory: ./reports
```

Алгоритм выгрузки:

1. создаётся каталог, если его нет;
2. во временный файл в этом же каталоге записывается CSV в UTF-8;
3. временный файл публикуется атомарным перемещением:

```java
Files.move(
    temporaryFile,
    targetFile,
    StandardCopyOption.ATOMIC_MOVE,
    StandardCopyOption.REPLACE_EXISTING);
```

4. временный файл удаляется, если публикация не удалась.

Если файловая система не поддерживает атомарное перемещение, выбрасывается ошибка `REPORT_EXPORT_FAILED`.

Преимущество подхода: при ошибке обновления ранее опубликованный отчёт остаётся доступным.

Формат CSV:

```text
status,count
RECEIVED,1
IN_PROGRESS,1
READY,1
ISSUED,1
OVERDUE,1
```

- `status` — статус заявки;
- `count` — количество заявок;
- `OVERDUE` — количество просроченных заявок.

## 12. Тесты

Все тесты запускаются через:

```bash
mvn verify
```

### Unit-тесты

`TicketServiceTest`:

- проверяет оба срока SLA с фиксированным `Clock`;
- проверяет просрочку ровно в срок и после него;
- проверяет полный цикл заявки;
- проверяет запрещённый переход;
- проверяет совместные фильтры и сортировку;
- проверяет отчёт с нулевыми значениями.

Тесты не поднимают контейнер Spring.

### Конкурентный тест

`ConcurrentAssignmentTest`:

- два потока одновременно назначают разных мастеров;
- старт синхронизируется `CountDownLatch`;
- ожидание ограничено по времени;
- проверяется ровно один успех и сохранение мастера победителя.

### Web-тесты

`TicketControllerWebTest`:

- `201 Created` и `Location`;
- успешная смена статуса;
- `400`, `404`, `409`;
- проверка поля `code` в Problem Details.

### Интеграционные тесты

- `RepairApplicationIntegrationTest` — полный HTTP-запрос через контроллер, сервис и хранилище;
- `SlaOverrideIntegrationTest` — переопределение `repair.sla.urgent=4h`;
- `InvalidSlaConfigurationTest` — отказ запуска при некорректной комбинации SLA.

### Тест выбранного модуля

`CsvWorkloadReportExporterTest`:

- проверяет заголовок и содержимое CSV;
- проверяет замену существующего отчёта;
- имитирует ошибку публикации и проверяет, что старый отчёт остался доступным;
- проверяет удаление временного файла после ошибки.

## 13. Частые проблемы

### `error: release version 25 not supported`

Maven запущен на JDK 21 или более старом. Решение:

```bash
export JAVA_HOME=/path/to/jdk-25
export PATH="$JAVA_HOME/bin:$PATH"
mvn -version
mvn clean verify
```

### `Port 8080 was already in use`

Порт занят другим запущенным экземпляром. Найти процесс:

```bash
ss -ltnp 'sport = :8080'
```

Остановить:

```bash
kill <PID>
```

Или запустить на другом порту:

```bash
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar --server.port=8081
```

## 14. Шпаргалка команд

```bash
# Проверить JDK
mvn -version

# Собрать и прогнать все тесты
mvn clean verify

# Запустить приложение
mvn spring-boot:run

# Собрать jar
mvn clean package

# Запустить jar
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar

# Запустить с другим SLA
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar --repair.sla.urgent=4h

# Запустить на другом порту
java -jar target/repair-shop-0.0.1-SNAPSHOT.jar --server.port=8081

# Посмотреть заявки
curl http://localhost:8080/tickets

# Создать заявку
curl -i -X POST http://localhost:8080/tickets \
  -H 'Content-Type: application/json' \
  -d '{"deviceName":"Laptop","issueDescription":"Does not boot","priority":"URGENT"}'

# Назначить мастера
curl -i -X PATCH http://localhost:8080/tickets/<id>/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"IN_PROGRESS","technicianId":"tech-1"}'

# Завершить ремонт
curl -i -X PATCH http://localhost:8080/tickets/<id>/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"READY","resolution":"Power connector replaced"}'

# Выдать устройство
curl -i -X PATCH http://localhost:8080/tickets/<id>/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"ISSUED"}'

# Получить отчёт
curl http://localhost:8080/reports/workload

# Выгрузить CSV
curl -X POST http://localhost:8080/reports/workload/export
```
