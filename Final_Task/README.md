# Мастерская по ремонту

Приложение на Spring Boot для приёма устройств в ремонт, назначения мастеров, завершения ремонта, выдачи устройств, отчёта о загрузке и браузерного интерфейса.

## Стек

- JDK 25 без preview-функций
- Maven
- Spring Boot `4.2.0` (зафиксирована в `pom.xml`)
- JUnit Jupiter

## Зависимости

| Зависимость | Назначение |
|---|---|
| `spring-boot-starter-webmvc` | REST-контроллеры, Spring MVC, встроенный Tomcat и статический интерфейс |
| `spring-boot-starter-validation` | Jakarta Validation для HTTP DTO запросов |
| `spring-boot-starter-security` | HTTP Basic, роли `TECHNICIAN` и `MANAGER`, защита маршрутов |
| `spring-boot-starter-actuator` | Публичный health endpoint |
| `spring-boot-configuration-processor` | Метаданные для IDE для `@ConfigurationProperties` |
| `spring-boot-starter-test` | JUnit Jupiter, AssertJ, Mockito и поддержка тестов Spring |
| `spring-boot-starter-webmvc-test` | MockMvc и поддержка web-тестов, включая `TestRestTemplate` |
| `spring-boot-starter-restclient` (test scope) | `RestTemplateBuilder`, необходимый `TestRestTemplate` в интеграционных тестах |
| `spring-boot-starter-security-test` (test scope) | `httpBasic(...)` и другие средства тестирования Spring Security |

Локальные HTTP-заглушки модуля асинхронности используют встроенный в JDK `com.sun.net.httpserver.HttpServer`, поэтому отдельных зависимостей не требуют.

## Сборка, запуск и тесты

```bash
./mvnw clean verify
./mvnw spring-boot:run
```

`mvn verify` запускает все обязательные тесты: unit, web, интеграционные, конкурентные, тесты выбранных модулей и тесты безопасности.

Приложение запускается на `http://localhost:8080`.

## Браузерный интерфейс

Откройте `http://localhost:8080`.

Интерфейс позволяет:

- принимать устройства в ремонт;
- смотреть очередь, фильтровать по статусу и приоритету;
- назначать мастера, завершать ремонт и выдавать устройство;
- открывать сводку заявки с оценками наличия запчастей и срока поставки;
- смотреть отчёт о загрузке и выгружать его в CSV.

Смена статуса требует роль `TECHNICIAN`, отчёт — роль `MANAGER`. В демонстрационной конфигурации используются логины `technician` и `manager`, пароли по умолчанию `tech-secret` и `manager-secret`. Пароли можно переопределить переменными окружения `REPAIR_TECHNICIAN_PASSWORD` и `REPAIR_MANAGER_PASSWORD`.

## Демонстрационные данные

Демоданные включены по умолчанию (`repair.demo.enabled: true`). При запуске создаются:

- мастера `tech-1` (Анна Петрова) и `tech-2` (Борис Иванов);
- заявка `URGENT` в статусе `RECEIVED`, доступная для назначения;
- заявка `NORMAL` в статусе `IN_PROGRESS`;
- заявка `NORMAL` в статусе `READY`;
- заявка `URGENT` в статусе `ISSUED`.

Отключить демоданные: `--repair.demo.enabled=false`.

## Конфигурация YAML

`src/main/resources/application.yml`:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health

repair:
  sla:
    normal: 48h
    urgent: 8h
  report:
    directory: ./reports
  demo:
    enabled: true
  summary:
    parts-url: http://localhost:18081/parts
    delivery-url: http://localhost:18082/delivery
    timeout: 2s
  stubs:
    enabled: true
    parts-port: 18081
    delivery-port: 18082
    parts-delay: 0ms
    delivery-delay: 0ms
  security:
    technician-username: technician
    manager-username: manager
    technician-password: ${REPAIR_TECHNICIAN_PASSWORD:tech-secret}
    manager-password: ${REPAIR_MANAGER_PASSWORD:manager-secret}
```

Значения SLA связываются через `@ConfigurationProperties` с типом `Duration`. При запуске конфигурация проверяется: оба значения обязательны и положительны, а срочный срок должен быть строго меньше обычного. Некорректные значения останавливают приложение.

Переопределение без пересборки:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--repair.sla.urgent=4h
```

Тогда новая срочная заявка получит срок ремонта через четыре часа после времени приёма. Новая обычная заявка по-прежнему получит 48 часов.

Пример некорректной конфигурации:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--repair.sla.urgent=60h
```

Приложение откажется запускаться, потому что срочный SLA не меньше обычного.

Секреты можно подать снаружи, не меняя исходники:

```bash
REPAIR_TECHNICIAN_PASSWORD=change-me \
REPAIR_MANAGER_PASSWORD=change-me-too \
./mvnw spring-boot:run
```

## HTTP-цепочка: от приёма до выдачи

Принять устройство (публичный маршрут):

```bash
curl -i -X POST http://localhost:8080/tickets \
  -H 'Content-Type: application/json' \
  -d '{"deviceName":"Phone","issueDescription":"Broken screen","priority":"URGENT"}'
```

Ответ — `201 Created`, содержит DTO заявки и заголовок `Location`, например `http://localhost:8080/tickets/<id>`.

Прочитать заявку:

```bash
curl http://localhost:8080/tickets/<id>
```

Назначить мастера (роль `TECHNICIAN`):

```bash
curl -i -u technician:tech-secret \
  -X PATCH http://localhost:8080/tickets/<id>/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"IN_PROGRESS","technicianId":"tech-1"}'
```

Завершить ремонт (роль `TECHNICIAN`):

```bash
curl -i -u technician:tech-secret \
  -X PATCH http://localhost:8080/tickets/<id>/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"READY","resolution":"Replaced the screen"}'
```

Выдать устройство (роль `TECHNICIAN`):

```bash
curl -i -u technician:tech-secret \
  -X PATCH http://localhost:8080/tickets/<id>/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"ISSUED"}'
```

Сводка по заявке (публичный маршрут):

```bash
curl http://localhost:8080/tickets/<id>/summary
```

Пример ответа:

```json
{
  "ticketId": "<id>",
  "status": "RECEIVED",
  "partsAvailability": {"value": "Parts for Smartphone: in stock", "error": null},
  "deliveryEstimate": {"value": "Delivery: 1-2 days", "error": null}
}
```

Список и фильтрация заявок. Фильтры применяются совместно; сортировка: сначала срочные, затем время приёма по возрастанию, затем id по возрастанию:

```bash
curl 'http://localhost:8080/tickets?status=RECEIVED&priority=URGENT'
```

Отчёт о загрузке (роль `MANAGER`):

```bash
curl -u manager:manager-secret http://localhost:8080/reports/workload
```

Пример отказа: попытка выдать заявку, ремонт по которой не завершён, возвращает `409`:

```bash
curl -i -u technician:tech-secret \
  -X PATCH http://localhost:8080/tickets/<received-ticket-id>/status \
  -H 'Content-Type: application/json' \
  -d '{"status":"ISSUED"}'
```

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Cannot change ticket ... from RECEIVED to ISSUED",
  "code": "INVALID_TRANSITION"
}
```

## Выбранные модули

PostgreSQL не используется. Реализованы модули **файлы**, **HTTP и асинхронность** и **безопасность и эксплуатация**.

### Файлы (CSV-экспорт)

Отчёт о загрузке можно выгрузить в CSV (роль `MANAGER`):

```bash
curl -i -u manager:manager-secret \
  -X POST http://localhost:8080/reports/workload/export
```

Файл записывается в `repair.report.directory` (по умолчанию `./reports`) с именем `workload-report.csv`.

Формат CSV (UTF-8, разделитель — запятая, с заголовком):

```csv
status,count
RECEIVED,2
IN_PROGRESS,1
READY,1
ISSUED,1
OVERDUE,0
```

Последовательность записи:

1. создать целевой каталог;
2. записать временный файл в тот же каталог;
3. опубликовать его атомарным перемещением (`ATOMIC_MOVE` вместе с `REPLACE_EXISTING`) в `workload-report.csv`.

Если файловая система не поддерживает атомарное перемещение, запрос завершается ошибкой `500 REPORT_EXPORT_FAILED`. Неудачное обновление никогда не заменяет ранее опубликованный отчёт; эта граница покрыта тестом `CsvWorkloadReportExporterTest`.

### HTTP и асинхронность

`GET /tickets/{id}/summary` параллельно запрашивает два независимых локальных HTTP-источника:

- `repair.summary.parts-url` — оценка наличия запчастей;
- `repair.summary.delivery-url` — оценка срока поставки.

Адреса и общий лимит ожидания `repair.summary.timeout` задаются в YAML. Обе заглушки запускаются приложением как отдельные HTTP-серверы на портах `repair.stubs.parts-port` и `repair.stubs.delivery-port`.

Успешный ответ одной заглушки сохраняется, даже если вторая завершилась ошибкой или не уложилась в общий дедлайн. В этом случае соответствующее поле `error` содержит `timeout` или текст ошибки. Проверить частичный отказ можно так:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--repair.stubs.delivery-delay=5s --repair.summary.timeout=500ms"
```

Тогда сводка покажет успешную оценку запчастей и `timeout` для срока поставки. Граница покрыта `TicketSummaryServiceTest`, а реальные HTTP-заглушки — `TicketSummaryIntegrationTest`.

### Безопасность и эксплуатация

- `PATCH /tickets/{id}/status` доступен только роли `TECHNICIAN`.
- `GET /reports/workload` и `POST /reports/workload/export` доступны только роли `MANAGER`.
- `GET /actuator/health` публичен.
- Аноним на защищённом маршруте получает `401 UNAUTHORIZED`, пользователь с неподходящей ролью — `403 FORBIDDEN`.
- Пароли пользователей подаются через YAML/переменные окружения, а тесты используют случайные внешние значения.
- Интерфейс использует HTTP Basic: логин и пароль передаются только в заголовке `Authorization`.

Проверка:

```bash
curl -i http://localhost:8080/reports/workload
curl -i -u technician:tech-secret http://localhost:8080/reports/workload
curl -i -u manager:manager-secret http://localhost:8080/reports/workload
curl -i http://localhost:8080/actuator/health
```

## Архитектура

- `domain` — заявка, мастер, приоритеты, статусы, расчёт SLA, правила переходов и интерфейсы репозиториев. Без зависимостей от Spring.
- `application` — сценарии: создание заявки, смена статуса, поиск, отчёт о загрузке, сводка по заявке. Тестируются с подменами в памяти без контейнера Spring.
- `web` — REST-контроллеры, валидация HTTP DTO, маппер DTO и преобразование ошибок в Problem Details.
- `infrastructure` — репозитории в памяти, конфигурация Spring, демоданные, CSV-адаптер отчёта, HTTP-клиент сводки, локальные HTTP-заглушки и Spring Security.

Правила переходов находятся в `Ticket`. Расчёт срока — в `RepairSla`. Репозиторий заявок выполняет назначение атомарно через `ConcurrentHashMap.computeIfPresent`: обновление применяется только если ожидаемый статус всё ещё актуален. Поэтому два одновременных назначения дают ровно один успех; проигравший получает `409 INVALID_TRANSITION`, а в сохранённой заявке остаётся мастер из успешной операции.

## Формат ошибок

Ошибки возвращаются в формате RFC 9457 Problem Details с дополнительным полем `code`:

| Ситуация | HTTP | Код |
|---|---|---|
| Некорректный JSON, неизвестный статус/приоритет, пробельное обязательное текстовое поле | `400` | `INVALID_REQUEST` |
| Неизвестная заявка | `404` | `TICKET_NOT_FOUND` |
| Неизвестный мастер | `404` | `TECHNICIAN_NOT_FOUND` |
| Недопустимый переход или проигранная гонка | `409` | `INVALID_TRANSITION` |
| Ошибка атомарной публикации CSV | `500` | `REPORT_EXPORT_FAILED` |
| Нет аутентификации | `401` | `UNAUTHORIZED` |
| Недостаточно прав | `403` | `FORBIDDEN` |
