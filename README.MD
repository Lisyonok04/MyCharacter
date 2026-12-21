# Project My Character

Веб-приложение с геймификацией саморазвития: персонаж, характеристики, ветки развития, квесты, уровни и стрики.

## Стек технологий

* **Backend:** Java 25 (BellSoft Liberica), Spring Boot 3.5, Spring Data JPA, OpenAPI Generator
* **Frontend:** React 19 + Vite 8, в контейнере собирается и раздаётся nginx (он же проксирует API)
* **Античит:** Python 3.12, FastAPI + Uvicorn (проверка частоты действий игрока)
* **База данных:** PostgreSQL 18, Liquibase (автоматические миграции схемы `mc` и демо-данных)
* **Инфраструктура:** Docker Compose, Keycloak, Adminer, postgres-exporter, Prometheus, Grafana

---

## Требования и установка Docker

Для запуска проекта локально нужен только **Docker Desktop**:
https://www.docker.com/products/docker-desktop/

Установщик сам включает WSL 2 и ставит все нужные компоненты (отдельно WSL ставить не нужно).
* **Требования:** Windows 10/11, macOS или Linux.
* Если при запуске Docker Desktop пишет, что виртуализация не установлена — проверьте, что компонент WSL установлен и виртуализация включена в настройках BIOS, после чего перезагрузите компьютер.

---

## Быстрый запуск проекта (БД + Backend + Frontend + Античит)

1. Скопируй `.env.example` в `.env`. Заполни `KEYCLOAK_ADMIN_PASSWORD`, `KEYCLOAK_DB_PASSWORD`, `BACKEND_CLIENT_SECRET`, `GRAFANA_ADMIN_PASSWORD` и `POSTGRES_EXPORTER_PASSWORD` разными случайными значениями из менеджера паролей. Для нового экземпляра также задай пароль игровой БД в `DB_PASSWORD`. При обновлении существующей БД сохрани её действующий пароль.
2. Запусти `docker compose up --build -d --wait`. Первый запуск импортирует realm `mycharacter`. Ту же сборку запускает конфигурация IntelliJ IDEA **MyCharacter Full Stack**.
3. Открой http://localhost:3000 и выбери **Регистрация** на странице Keycloak и укажи логин, почту и пароль. После входа задай ник и имя персонажа, выбери пути развития и выполни задание. Повторный вход открывает сохранённый профиль. Кнопка «Выйти» завершает сеанс Keycloak.

| Сервис | Локальный адрес |
| --- | --- |
| Приложение | http://localhost:3000 |
| Keycloak и консоль администратора | http://localhost:8180, пользователь `admin`, пароль из `KEYCLOAK_ADMIN_PASSWORD` |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| Состояние backend | http://localhost:8080/actuator/health |

При смене порта фронтенда обнови `FRONTEND_PORT` и `WEB_ORIGIN`, при смене порта Keycloak обнови `KEYCLOAK_PORT` и `KEYCLOAK_PUBLIC_URL`. Origin и публичный URL задаются без завершающего слеша. Для Vite разрешён также http://localhost:5173. Из каталога `frontend` выполни `npm ci` и `npm run dev`. По умолчанию Vite проксирует `/api` в backend на порту 8080.

### Вход и доступ к API

React входит через публичный клиент `mycharacter-web` по Authorization Code с PKCE S256. Адаптер Keycloak хранит токены в памяти и обновляет их перед запросом. Spring проверяет подпись по JWKS, срок действия, издателя и получателя `character-api`. Игровые маршруты требуют scope `character.play`.

| Операция | Контракт |
| --- | --- |
| Найти своего персонажа | `GET /api/v1/character/me`. До создания профиля возвращает `404` и `message=PLAYER_NOT_CREATED` |
| Создать персонажа | `POST /api/v1/character/me` с `{"nickname":"Hero","characterName":"Путник"}`. Занятый ник возвращает `409` |
| Выбрать пути (при смене сохраняются XP и уровни прежних путей) | `GET /api/v1/character/branches` и `POST /api/v1/character/categories` с `{"branchIds":[1,2]}` |
| Прочитать задания | `GET /api/v1/character/{id}/quests` для собственного персонажа |
| Выполнить задание | `POST /api/v1/quests/{questId}/complete`. Backend определяет игрока по токену. Старый маршрут `/api/v1/tasks/{id}/complete` применяет те же правила |
| Сбросить демо-прогресс всех игроков | Только экземпляр с профилем Spring `demo-tools` и пользователь с правом `character.play` и явно назначенной realm-ролью `demo-admin`. После назначения роли нужен новый токен. Метод `POST /api/v1/dev/reset` |

Для игрового API передавай `Authorization: Bearer <access_token>`. Запрос без действительного токена получает `401`, запрос к чужому игроку получает `403`. В Swagger UI токен можно передать кнопкой **Authorize**.

Перед начислением опыта backend получает служебный токен через `client_credentials` и вызывает античит внутри сети Compose. FastAPI проверяет подпись RS256, издателя, срок действия, получателя `anticheat-api`, клиента `backend-service` и право `anticheat.validate`. Античит возвращает `429` при превышении частоты. Если проверка недоступна, backend возвращает `503`. В обоих случаях игрок сохраняет прежний XP. Лимиты задают `ANTI_CHEAT_MIN_INTERVAL_MS`, `ANTI_CHEAT_WINDOW_SECONDS` и `ANTI_CHEAT_MAX_ACTIONS`. Счётчики хранятся в памяти одного процесса античита и сбрасываются при его перезапуске.

### Панель администратора

Панель доступна по адресу http://localhost:3000/admin и по ссылке **Админка** в игре. Создавать игрового персонажа для входа в панель не требуется. Backend проверяет право `character.play` и realm-роль `game-admin` на всех маршрутах `/api/v1/admin/**`. Роль `demo-admin` даёт доступ только к отдельной операции сброса на демостенде.

1. В консоли Keycloak выбери realm `mycharacter`. На новом стенде импорт уже создаёт роль и настраивает клиент. Если realm существовал до обновления, создай realm-роль `game-admin`. В **Clients → mycharacter-web → Client scopes → mycharacter-web-dedicated → Scope** добавь её в список разрешённых ролей. В **Valid redirect URIs** клиента добавь адрес панели, например `http://localhost:3000/admin`, а для Vite также `http://localhost:5173/admin`. Сохрани прежние адреса входа.
2. В **Users → нужный пользователь → Role mapping → Assign role** назначь `game-admin` только администраторам игры. Выйди из игры и войди снова для получения нового токена.
3. Пересобери изменённые сервисы командой `docker compose up -d --build backend anticheat frontend`. При старте backend Liquibase применит миграцию `008-admin.sql`.

Панель обновляет данные каждые 30 секунд. DAU считает уникальных игроков, выполнивших хотя бы одно задание сегодня. Журнал показывает 30 последних действий с идентификатором администратора из Keycloak. Поиск по почте работает для профилей с заполненным полем `mc.players.email`.

- Удаление архивирует квест, сохраняет историю выполнения и снимает зависимость у дочерних квестов. Разовый квест доступен до первого выполнения. Дочернее задание открывается после выполнения родительского. Скрытые сферы недоступны для выбора и выполнения заданий.
- Временная или постоянная блокировка закрывает доступ к игровому профилю, в том числе с уже выданным токеном. Срок проверяется при запросе. Исключение из рейтинга и Shadowban сохраняются в PostgreSQL. Отдельного публичного рейтинга в проекте пока нет.
- Настройка интервала из панели имеет приоритет над `ANTI_CHEAT_MIN_INTERVAL_MS`. Backend передаёт интервал в FastAPI при проверке действия. При ответе 429 в очередь попадает событие с нулевой наградой.
- Риск начисления равен доле суточного порога XP в процентах, максимум 100. Например, при 300 XP и пороге риска 70 проверка начинается с 210 XP за день. Опыт зачисляется до решения модератора. Отклонение один раз отменяет награду персонажа, ветки и характеристик, сохраняя факт выполнения и серию.

### Оформление входа и поля регистрации

Тема `mycharacter` наследует стандартные формы Keycloak. Стили находятся в `keycloak/themes/mycharacter/login/resources/css/mycharacter.css`, русские подписи в `login/messages` внутри темы. Compose подключает тему к контейнеру Keycloak. На новом стенде realm сразу использует её для входа и регистрации.

Для обновления ранее созданного стенда выполни `docker compose up -d --wait keycloak`. В Admin Console выбери realm `mycharacter`, затем в **Realm settings → Themes → Login theme** выбери `mycharacter`. В **Realm settings → User profile** открой `firstName` и `lastName`, отключи обязательность и оставь право просмотра и редактирования только администратору. В **Localization** можно выбрать русский язык по умолчанию и включить английский. Эти изменения применяются к действующему realm с его пользователями.

### Существующие игроки и обслуживание Keycloak

Liquibase сохраняет числовые ID игроков и прогресс. Для новых персонажей backend записывает проверенные `iss` и `sub` в `mc.players.oidc_issuer` и `oidc_subject`. Старые строки, включая демо-профиль, остаются без привязки. Чтобы перенести существующего игрока, администратор подтверждает владельца, создаёт или находит его аккаунт в нужном realm и **до создания нового персонажа** связывает старую строку с этим аккаунтом. Пример для `psql` с заранее заданными переменными `issuer`, `subject` и `player_id`:

```sql
UPDATE mc.players
SET oidc_issuer = :'issuer', oidc_subject = :'subject'
WHERE id = :'player_id' AND oidc_subject IS NULL
RETURNING id;
```

Возвращённый ID должен совпасть с выбранным игроком. Значение `issuer` берётся из discovery-документа realm, `subject` соответствует ID пользователя в этом realm. Совпадение почты или ника не подтверждает владение. Старые токены и пароли приложения после перехода больше не дают доступ. Пароли для входа задаются в Keycloak.

Keycloak хранит пользователей, настройки и ключи подписи в отдельной БД и томе `keycloak-db`. Для восстановления всего приложения нужны резервные копии обеих БД. Файл `keycloak/mycharacter-realm.json` задаёт начальную конфигурацию. При повторном запуске Keycloak пропускает существующий realm. Меняй redirect URI, роли и секрет служебного клиента в действующем realm через Admin Console или Admin API. При ротации секрета обнови также `BACKEND_CLIENT_SECRET` у backend. [Документация по импорту realm](https://www.keycloak.org/server/importExport)

Compose использует один экземпляр Keycloak с локальным кэшем (`KC_CACHE=local`). При переходе на несколько экземпляров настрой кластерный кэш. Стенд рассчитан на локальный HTTP и loopback-порты. Для внешнего развёртывания настрой HTTPS и постоянный публичный issuer до регистрации игроков. Для писем подтверждения и восстановления пароля подключи SMTP, затем включи соответствующие действия в realm. Для административных аккаунтов настрой обязательный второй фактор.

### Проверки

Для тестов backend используй отдельную PostgreSQL с тестовыми данными. Из каталога `backend` запусти `mvn test` с переменными `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` для этой базы и тестовым значением `BACKEND_CLIENT_SECRET`. В каталоге `frontend` команды `npm ci`, `npm run lint` и `npm run build` проверяют клиент.

Для сквозной проверки укажи URL **тестового** стенда. Скрипту нужны Chrome или Chromium и `uv`. Он регистрирует отдельного пользователя, создаёт персонажа, выбирает ветку, выполняет квест, проверяет награду после обновления страницы и входит повторно. Созданный профиль остаётся в тестовой базе.

```bash
uv run tests/player_journey.py http://localhost:3000
```

## Параметры подключения к БД (PostgreSQL 18)

При первом старте **Liquibase** автоматически создаёт схему `mc`, все таблицы и наполняет базу тестовыми данными (`001-init-schema.sql`, `002-seed-demo-data.sql`).

| Параметр | Значение |
| :--- | :--- |
| **Host / Port** | `localhost` / `15432` |
| **Database** | `mycharacter` |
| **User / Password** | `DB_USERNAME` / `DB_PASSWORD` из `.env` |
| **Schema** | `mc` |

### Веб-интерфейс к БД (Adminer)

Для просмотра таблиц через браузер можно запустить встроенный сервис Adminer (будет доступен по адресу http://localhost:8081):

```bash
docker compose --profile tools up -d
```

---

## Мониторинг игровой БД

Мониторинг запускается вместе с приложением. Если у тебя уже есть `.env`, добавь два разных пароля в `GRAFANA_ADMIN_PASSWORD` и `POSTGRES_EXPORTER_PASSWORD` перед запуском. Остальные настройки имеют значения по умолчанию.

| Сервис | Адрес | Переменная порта |
| --- | --- | --- |
| Grafana, дашборд PostgreSQL | http://localhost:3001/d/postgresql-overview | `GRAFANA_PORT` |
| Prometheus | http://localhost:9090/targets | `PROMETHEUS_PORT` |
| postgres-exporter | http://localhost:9187/metrics | `POSTGRES_EXPORTER_PORT` |

При первом запуске Grafana создаёт пользователя `GRAFANA_ADMIN_USER` (по умолчанию `admin`) с паролем из `GRAFANA_ADMIN_PASSWORD`. Для уже созданной учётной записи меняй пароль через Grafana. Если ранее использовал `admin/admin`, смени пароль сразу после входа.

При запуске контейнер `exporter-init` подключается к игровой базе с правами `DB_USERNAME`, создаёт выделенную роль `mc_exporter` с правами `pg_monitor` и задаёт ей пароль из `POSTGRES_EXPORTER_PASSWORD`. Для этого нужны права на создание ролей и выдачу `pg_monitor` (они есть у начального пользователя образа PostgreSQL). Завершение `exporter-init` с кодом 0 штатное. Повторный запуск обновляет пароль сборщика, включая стенды с существующим томом БД. Метрики базы Keycloak не собираются.

Prometheus опрашивает сборщик каждые 15 секунд. Через минуту после старта можно проверить все панели командой `python3 tests/monitoring.py`. Скрипт запросит пароль Grafana. При нестандартных настройках передай `DB_NAME`, `GRAFANA_PORT` и `GRAFANA_ADMIN_USER` через переменные окружения. Конфигурация и дашборд находятся в `monitoring/`.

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

Полное удаление локального стенда стирает игровые данные, базу Keycloak с аккаунтами и ключами, настройки Grafana и историю метрик. Эта команда предназначена для одноразового стенда:
```bash
docker compose down -v && docker compose up --build -d
```

---

## Что генерируется при сборке (в git не хранится)

Эти папки создаются сборкой и специально удалены из репозитория, чтобы не дублировать исходники:

* `backend/target/` — классы, сгенерированный OpenAPI-код (`target/generated-sources/character-api`) и копии ресурсов; пересоздаётся `mvn package` или сборкой образа
* `frontend/dist/` — результат `npm run build`, нужен только внутри образа
* `frontend/node_modules/`, `.venv/`, `__pycache__/`

Настройки клиентов и прав для нового стенда хранятся в `keycloak/mycharacter-realm.json`.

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