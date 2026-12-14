# Project My Character

Веб-приложение с геймификацией саморазвития: персонаж, характеристики, ветки развития, квесты, уровни и стрики.

## Стек технологий

* **Backend:** Java 25 (BellSoft Liberica), Spring Boot 3.5, Spring Data JPA, OpenAPI Generator
* **Frontend:** React 19 + Vite 8, в контейнере собирается и раздаётся nginx (он же проксирует API)
* **Античит:** Python 3.12, FastAPI + Uvicorn (проверка частоты действий игрока)
* **База данных:** PostgreSQL 18, Liquibase (автоматические миграции схемы `mc` и демо-данных)
* **Инфраструктура:** Docker, Docker Compose, Adminer

---

## Требования и установка Docker

Для запуска проекта локально нужен только **Docker Desktop**:
https://www.docker.com/products/docker-desktop/

Установщик сам включает WSL 2 и ставит все нужные компоненты (отдельно WSL ставить не нужно).
* **Требования:** Windows 10/11, macOS или Linux.
* Если при запуске Docker Desktop пишет, что виртуализация не установлена — проверьте, что компонент WSL установлен и виртуализация включена в настройках BIOS, после чего перезагрузите компьютер.

---

## Быстрый запуск проекта (БД + Backend + Frontend + Античит)

1. В корневой папке проекта `MyCharacter` создайте файл `.env` на основе шаблона `.env.example` (можно просто скопировать и переименовать `.env.example` в `.env`).
2. Запустите весь стек одним из двух способов:

### Способ 1. Через терминал (из корневой папки `MyCharacter`)

```bash
docker compose up --build -d
```

### Способ 2. Одной кнопкой в IntelliJ IDEA

Выберите в верхней панели запуска конфигурацию **`MyCharacter Full Stack`** и нажмите **Run (`▶`)** (либо нажмите на зелёную двойную стрелку `▶▶` слева от `services:` внутри файла `docker-compose.yml`).

---

## Доступные сервисы и эндпоинты

После запуска контейнеров в браузере доступны:

| Сервис | Адрес |
| :--- | :--- |
| **Frontend (SPA)** | http://localhost:3000 |
| **Backend REST API** | http://localhost:8080/api/v1 |
| **Swagger UI (документация API)** | http://localhost:8080/swagger-ui/index.html (или через фронт: http://localhost:3000/swagger-ui/index.html) |
| **Античит** | http://localhost:8000 (открытый Swagger: http://localhost:8000/docs) |
| **Healthcheck приложения и БД** | http://localhost:8080/actuator/health |
| **Healthcheck античита** | http://localhost:8000/healthz |
| **Prometheus (метрики БД)** | http://localhost:9090 |
| **Grafana (дашборды)** | http://localhost:3001 (логин/пароль: `admin`/`admin`) |

Порты задаются в `.env`: `FRONTEND_PORT`, `BACKEND_PORT`, `ANTI_CHEAT_PORT`, `DB_EXTERNAL_PORT`.

### Как части связаны между собой

Внутри docker-сети контейнеры обращаются друг к другу по именам сервисов (`db`, `backend`, `anticheat`, `frontend`). Наружу публикуются только порты из таблицы выше, а фронт в образе собран с `VITE_API_BASE_URL=/api/v1`, то есть браузер ходит на свой же origin, а nginx в контейнере фронта раздаёт маршруты:

* `/api/v1/security/*` → `anticheat:8000`
* `/api/*`, `/swagger-ui/*`, `/v3/api-docs/*`, `/actuator/*` → `backend:8080`
* всё остальное → статика SPA (`index.html`)

Проверка связки без браузера:

```bash
curl http://localhost:3000/api/v1/character/1
curl -X POST http://localhost:3000/api/v1/security/validate-action \
  -H 'Content-Type: application/json' \
  -d '{"playerId":1,"actionType":"COMPLETE_TASK","actionId":1}'
```

Правила античита настраиваются в `.env`: `ANTI_CHEAT_MIN_INTERVAL_MS`, `ANTI_CHEAT_WINDOW_SECONDS`, `ANTI_CHEAT_MAX_ACTIONS`.

> Пока фронт не вызывает античит из кода: эндпоинт доступен и маршрутизируется, но бэкенд при начислении опыта его не опрашивает.

### Аутентификация и служебные эндпоинты

| Метод | Назначение |
| :--- | :--- |
| `POST /api/v1/auth/register` | создаёт аккаунт и базовые характеристики, отвечает `201` и `{token, playerId, nickname}` |
| `POST /api/v1/auth/login` | возвращает тот же ответ при верных данных, иначе `401` |
| `GET /api/v1/character/me` | профиль того игрока, чей токен стоит в заголовке |
| `POST /api/v1/dev/reset` | сброс демо-состояния: удаляет закрытые квесты и выбранные ветки, обнуляет уровни/XP/стрики и откатывает статы к стартовым; аккаунты, пароли и справочники не трогаются |

Все защищённые запросы идут с заголовком `Authorization: Bearer <token>` — фронтенд сам кладёт токен в `localStorage` и подставляет его.

Как устроено без лишних зависимостей:

* токен — это `<payload b64url>.<подпись HMAC-SHA256>`, где payload = `{playerId}:{срок действия}`; состояние в памяти не хранится, поэтому токен переживает перезапуск контейнера, а подделать его можно только зная `AUTH_TOKEN_SECRET`
* пароли хранятся как PBKDF2WithHmacSHA256 со случайной солью (`pbkdf2$<итерации>$<соль>$<хэш>`), сравнение — за постоянное время
* у аккаунтов из миграций (`demo@mycharacter.ru`) хэша нет — для них подходит любой пароль от 4 символов, о чём сказано на экране входа; у зарегистрированных пароль проверяется
* колонка `password_hash` появляется в миграции `005-auth.sql`

Настройки: `AUTH_TOKEN_SECRET` (обязательно свой вне локальной разработки) и `AUTH_TOKEN_TTL_MINUTES` (по умолчанию 7 дней).

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"demo@mycharacter.ru","password":"demo"}' | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
curl -s http://localhost:8080/api/v1/character/me -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/v1/dev/reset
```

### Что вызывает фронтенд из API

Отдельного мок-сервера больше нет: интерфейс работает только с реальным бэкендом.

| Экран | Запросы |
| :--- | :--- |
| Вход и регистрация | `POST /auth/login`, `POST /auth/register` |
| Сразу после входа | `GET /character/me` — по ответу выбирается экран (нет выбранных веток → выбор путей) |
| Выбор путей | `GET /character/branches?playerId=…`, затем `POST /character/categories` с `{playerId, branchIds:[…id веток…]}` |
| Дашборд | `GET /character/{id}` и `GET /character/{id}/quests` |
| Кнопка «Выполнить» | `POST /quests/{questId}/complete` с `{playerId}` |
| «Сбросить демо» | `POST /dev/reset` |

`frontendId` (`sport`, `coding`, …) нужен только как стабильный ключ разметки карточек; бэкенду передаются числовые `id` веток из ответа `/character/branches`.

### Запуск фронтенда в dev-режиме (горячая перезагрузка)

```bash
cd frontend && npm install && npm run dev
```

Vite поднимется на http://localhost:5173 и проксирует `/api/v1/security` на античит (:8000), `/api` — на бэкенд (:8080).

---

## Параметры подключения к БД (PostgreSQL 18)

При первом старте **Liquibase** автоматически создаёт схему `mc`, все таблицы и наполняет базу тестовыми данными (`001-init-schema.sql`, `002-seed-demo-data.sql`).

| Параметр | Значение |
| :--- | :--- |
| **Host / Port** | `localhost` / `15432` |
| **Database** | `mycharacter` |
| **User / Password** | `postgres` / `password` |
| **Schema** | `mc` |

### Веб-интерфейс к БД (Adminer)

Для просмотра таблиц через браузер можно запустить встроенный сервис Adminer (будет доступен по адресу http://localhost:8081):

```bash
docker compose --profile tools up -d
```

---

## Мониторинг (Prometheus + Grafana)

Сбор метрик PostgreSQL подключён через `postgres-exporter` — отдельный сервис в `docker-compose.yml`, который подключается к БД и отдаёт метрики (соединения, транзакции, кэш, дедлоки и т.д.), а Prometheus их периодически забирает. Код приложений при этом не меняется.

| Сервис | Назначение | Адрес |
| :--- | :--- | :--- |
| **Prometheus** | сбор и хранение метрик | http://localhost:9090 |
| **Grafana** | визуализация (дашборд «PostgreSQL» создаётся автоматически) | http://localhost:3001 |
| **postgres-exporter** | метрики PostgreSQL для Prometheus | http://localhost:9187/metrics |

Всё поднимается вместе с основным стеком (`docker compose up -d`), отдельно включать ничего не нужно. Доступ к Grafana: `admin`/`admin` (задаётся в `.env` через `GRAFANA_ADMIN_USER`/`GRAFANA_ADMIN_PASSWORD`), порты — `PROMETHEUS_PORT`, `GRAFANA_PORT`, `POSTGRES_EXPORTER_PORT`.

Конфиги лежат в папке `monitoring/`:

* `monitoring/prometheus/prometheus.yml` — что и как скрейпит Prometheus
* `monitoring/grafana/provisioning/` — автоматическое подключение датасource Prometheus и дашбордов
* `monitoring/grafana/dashboards/postgresql.json` — дашборд «PostgreSQL»

---

## Управление контейнерами и сброс БД

Проверка статуса запущенных контейнеров:
```bash
docker compose ps
```

Просмотр логов бэкенда и базы данных:
```bash
docker compose logs -f backend
docker compose logs -f db
docker compose logs -f anticheat
docker compose logs -f frontend
```

Остановка контейнеров (данные в БД сохраняются):
```bash
docker compose down
```

Полный сброс базы данных и пересоздание схемы с нуля (при изменении миграций):
```bash
docker compose down -v && docker compose up --build -d
```

---

## Что генерируется при сборке (в git не хранится)

Эти папки создаются сборкой и специально удалены из репозитория, чтобы не дублировать исходники:

* `backend/target/` — классы, сгенерированный OpenAPI-код (`target/generated-sources/character-api`) и копии ресурсов; пересоздаётся `mvn package` или сборкой образа
* `frontend/dist/` — результат `npm run build`, нужен только внутри образа
* `frontend/node_modules/`, `.venv/`, `__pycache__/`

Единственный источник правок — `backend/src`, `frontend/src`, `anticheat/app`.

---

## Экспорт и импорт дампа БД

Для обмена текущим состоянием базы данных между участниками команды:

**Экспорт дампа в файл `dumps/mc.sql`:**
```bash
docker compose exec db pg_dump -U postgres -d mycharacter --schema=mc --no-owner --clean --if-exists -f /tmp/mc.sql
docker compose cp db:/tmp/mc.sql dumps/mc.sql
```

**Импорт дампа из файла `dumps/mc.sql`:**
```bash
docker compose cp dumps/mc.sql db:/tmp/mc.sql
docker compose exec db psql -U postgres -d mycharacter -v ON_ERROR_STOP=1 -f /tmp/mc.sql
```