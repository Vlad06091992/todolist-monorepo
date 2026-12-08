# task-tracker - учебный проект роадмапа от Сергея Жукова
Цель проекта - ознакомиться на практике с микросервисной архитектурой, кафкой.
Мною был выбран несколько специфический стек, исходя из моего бэкграунда и интересующих меня подходов разработки.
Было интересно познакомиться с реактивщиной, явно поработать и изучить основные методы Mono и Flux, а также ознакомиться с тем
как порою сочетается реактивный и обычный код в одном проекте.

Также, имея некоторый бэкграунд разработки на javascript, было интересно написать один сервис на nestJS, организовав его коммуникацию
с остальными через kafka.

Фронтенду в этом проекте уделялось внимания меньше всего, дабы сэкономить время, фронт почти полностью был навайбкожен с помощью ИИ.
Стек ангуляр и rxjs был выбран исходя из моего желания познакомиться с ним поближе)

Из явных упущений на данный момент
- хранение jwt в localStorage на фронте, возможно стоит переделать всю авторизацию на работу с куками, будь это реальынй проект
- ендпоинты  /api/tasks/reports/users-with-finished-tasks /api/tasks/reports/users-with-finished-tasks/count
  не защищены, и сделаны исключительно для task-tracker-scheduler. При деплое они прикрыты конфигом nginx на сервере. По хорошему, 
  конечно, надо сделать их защищенными
- при написании тестов активно использовал ИИ
Из планов на будущее, проект может стать учебной партой для следующих активностей:
- прикрутить инструменты для мониторинга и логирования(Prometheus + Grafana + Loki ), sentry для фронта
- настроить ci/cd(прогоны тестов, деплой)
- ознакомиться и интегрировать проекты в kubernetes/helm

Текст ниже помог сгенерировать ИИ)

# todolist-monorepo — запуск из консоли

Task-tracker: Java-сервисы (Spring Boot 4, Java 21), NestJS-сервис суммаризации и Angular-фронтенд, связанные через Kafka.

Поток: **backend** (REST API, задачи) → **scheduler** (по расписанию собирает данные) → **summarization-server** (отчёт через GigaChat) → **email-sender** (письма). **frontend** (Angular SPA) ходит в backend по `/api`.

## Требования

| Что | Версия | Зачем |
|---|---|---|
| JDK | 21 | Gradle-сервисы (toolchain) |
| Node.js | 20+ (в репо и Docker-образах — 24) | summarization-server, frontend |
| PostgreSQL | 16 | две БД (backend, email-sender) |
| Docker | — | Kafka (+ kafka-ui), preprod-стек |

## 1. Инфраструктура

Kafka — из корня репо (`docker-compose.yaml`: kafka :9092 — с хоста, :29092 — между контейнерами + kafka-ui :8091):

```bash
docker compose up -d
```

PostgreSQL — в dev-compose его **нет**, обе БД ждут на `localhost:5440`:

```bash
docker run -d --name task-tracker-postgres \
  -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres \
  -p 5440:5432 postgres:16

# создать обе БД (схему накатит Liquibase при старте сервисов)
docker exec task-tracker-postgres psql -U postgres \
  -c "CREATE DATABASE todolist" -c "CREATE DATABASE \"email-sender-db-2\""
```

## 2. Сервисы (5 терминалов)

### backend — REST API, порт **8080** (WebFlux, base-path `/api`)

```bash
cd task-tracker-backend
./gradlew bootRun
```

### email-sender — письма, порт **8077**

`.env` подхватывается сам (`spring.config.import: optional:file:.env[.properties]`),
запускать **из каталога сервиса**. В dev-`.env` уже лежат `MAIL_USERNAME`/`MAIL_PASSWORD`;
для default-профиля добавьте туда `spring.mockDelivery=true` — в yaml он задан только в preprod-профиле, без него контекст не поднимется:

```bash
cd task-tracker-email-sender
./gradlew bootRun
```

### scheduler — планировщик, порт **8075**

```bash
cd task-tracker-scheduler
./gradlew bootRun
```

Джобы по cron'у (переопределяются env `REPORT_PLAN_CRON` / `REPORT_GENERATE_CRON`):
- **plan** — подготовка батчей: `0 50 23 * * *` (ежедневно в 23:50);
- **generate** — генерация отчёта: `0 55 23 * * *` (ежедневно в 23:55), внутри обрабатывает страницы с интервалом 3 мин.

С summarization общается **через Kafka** (request/reply): шлёт `reports.summarization.requested`, ждёт `reports.summarization.completed`. Единственный HTTP-клиент scheduler'а — backend (`app.backend.base-url`).

### summarization-server — GigaChat-отчёты, порт **3000**

`.env` читает сам (NestJS ConfigModule), запускать из каталога сервиса.
Консьюмер `reports.summarization.requested`, результат публикует в `reports.summarization.completed` (с пробросом заголовков — RPC-паттерн). Подробнее — в `task-tracker-summarization-server/README.md`:

```bash
cd task-tracker-summarization-server
npm ci
npm run start:dev
```

### frontend — Angular SPA, `ng serve` (порт **4200**)

```bash
cd task-tracker-frontend
npm ci
npm start
```

`proxy.conf.json` проксирует `/api/auth`, `/api/user`, `/api/tasks` на backend `http://127.0.0.1:8080`.

## 3. Проверка

Kafka-ui: http://localhost:8091 (кластер `local`).

Сценарий через backend (base-path `/api`):

```bash
# регистрация (письмо-приветствие уйдёт через Kafka → email-sender)
curl -X POST http://localhost:8080/api/auth/sign-up \
  -H 'Content-Type: application/json' \
  -d '{"login":"testuser","email":"test@example.com","password":"secret1"}'

# вход — из ответа взять token
curl -X POST http://localhost:8080/api/auth/sign-in \
  -H 'Content-Type: application/json' \
  -d '{"login":"testuser","password":"secret1"}'

# текущий пользователь
curl http://localhost:8080/api/users/me -H 'Authorization: Bearer <TOKEN>'

# данные для отчёта + счётчик (их читает scheduler)
# ⚠️ оба эндпоинта БЕЗ JWT-авторизации (permitAll в SecurityConfig) — наружу закрыты root-nginx'ом на сервере
curl 'http://localhost:8080/api/tasks/reports/users-with-finished-tasks?from=2026-01-01T00:00:00&page=1&pageSize=20'
curl 'http://localhost:8080/api/tasks/reports/users-with-finished-tasks/count?from=2026-01-01T00:00:00'
```

Ручной прогон джоб scheduler'а (cron'ы: plan — 23:50, generate — 23:55):

```bash
curl -X POST http://localhost:8075/test/jobs/prep
curl -X POST http://localhost:8075/test/jobs/main
```

Ручной прогон summarization (в обход Kafka, напрямую в GigaChat; от 1 до 10 пользователей в payload):

```bash
curl -X POST http://localhost:3000/dev/send \
  -H 'Content-Type: application/json' \
  -d '{"payload":[{"login":"testuser","completedLast24h":["сделал задачу"],"activeTasks":1}]}'
```

## Порты и endpoints

| Сервис | Порт | БД | Ключевое |
|---|---|---|---|
| backend | 8080 | `todolist` @ 5440 | `/api/auth/*`, `/api/tasks*` (включая `/api/tasks/reports/*`), `/api/users/me` |
| frontend | 4200 (dev), 3333 (preprod) | — | SPA, прокси `/api` → backend |
| email-sender | 8077 | `email-sender-db-2` @ 5440 | консьюмер `notifications.email.requested` |
| scheduler | 8075 | — | cron-джобы, Kafka request/reply к summarization, producer `notifications.email.requested` |
| summarization | 3000 | — | consumer `reports.summarization.requested` → producer `reports.summarization.completed` |
| kafka | 9092 (+29092 для контейнеров) | — | топики создаются автоматически |
| kafka-ui | 8091 | — | http://localhost:8091 |
| postgres | 5440 | — | postgres/postgres |

## Preprod

`docker-compose.preprod.yaml` поднимает весь стек в Docker (параметры — в `.env.preprod`):

```bash
docker compose -f docker-compose.preprod.yaml --env-file .env.preprod up -d
```

Порты: frontend :3333, backend :8079, kafka-ui :8092, pgadmin :5051 (admin@example.com/admin).
Postgres наружу не проброшен (только внутри docker-сети); при первом старте `init-db/create-dbs.sh`
создаёт `email-sender-db`, а основная БД называется `todolist_db` (из `DB_NAME`).

⚠️ В `.env.preprod` коммитнуты реальные dev/preprod-секреты (JWT, почта, GigaChat-ключ) — не переиспользовать в prod.

## Примечания

- Два эндпоинта `/api/tasks/reports/users-with-finished-tasks` и `/api/tasks/reports/users-with-finished-tasks/count` **не защищены авторизацией** (`permitAll` в `SecurityConfig`) — их использует scheduler; наружу закрыты root-nginx'ом на сервере, где крутится проект (репозиторный nginx фронтенда их **не** блокирует).
- Схема БД создаётся **Liquibase** при старте backend/email-sender (`ddl-auto: validate`).
- Порядок старта Java-сервисов не критичен — Kafka-консьюмеры переподключаются сами; но чтобы видеть весь поток, запускай в порядке выше.
- Топики Kafka создаются автоматически (`AUTO_CREATE_TOPICS_ENABLE: true` в compose).
- Секреты: почта — в `.env` email-sender, GigaChat-ключ — в `.env` summarization (dev-значения в репо); JWT-секрет backend'а — в `application.yaml` (в preprod — через `JWT_SECRET` в `.env.preprod`).
- Тесты: 102 юнит-теста по всем четырём сервисам, одной командой — см. [TESTING.md](TESTING.md).
- Сборка без запуска: `./gradlew build` (Java) / `npm run build` (Nest, Angular).
