# Внешний Nginx

По умолчанию запускается [локальный HTTPS-стенд](../security/README.md) с mTLS и отдельным Nginx. Для HTTP-разработки используй `docker compose -f compose.dev.yaml up --build -d --wait`. Файл `compose.dev.yaml` объединяет `compose.base.yml` и `docker-compose.dev.yml`. В production точкой входа служит `docker-compose.prod.yml`, который подключает ту же базу и `compose.prod.yml`. При переходе со старой схемы на том же проекте сначала выполни `docker compose -f compose.dev.yaml down` без удаления томов, чтобы освободить порты и пересоздать сети.

| Адрес | Dev | Production |
| --- | --- | --- |
| Приложение | http://localhost:3000 | `WEB_ORIGIN` |
| API | `/api/v1/` на том же адресе | Тот же путь, JWT проверяет Spring |
| Вход | http://localhost:8180 | `KEYCLOAK_PUBLIC_URL` на отдельном домене |
| Консоль Keycloak | http://localhost:8180/admin/ | Закрыта, администрирование через CLI в контейнере |
| Swagger и демо-инструменты | Напрямую через localhost:8080 | Отключены |
| Actuator | localhost:8080/actuator/health | Только 127.0.0.1:8081 внутри backend |
| Базы, Grafana и Prometheus | Игровая БД и мониторинг доступны на loopback | Без опубликованных портов |

Внешний Nginx передаёт статику на `frontend:80`, игровые запросы на `backend:8080`. У Keycloak в production открыты только `/realms/mycharacter/` и `/resources/`. Keycloak задаёт собственную CSP для форм входа. На домене React действует отдельная политика. Для Vite HMR сохраняется прокси через Nginx на localhost:3000. Если поменял порты, проверь также `frontend/vite.config.js` и `VITE_KEYCLOAK_URL` в окружении Vite.

## Production

Схема рассчитана на один Docker-хост. Nginx завершает TLS, внутри Docker используется HTTP. Обе DNS-записи должны вести на сервер с доступными извне TCP 80 и 443. Для первого выпуска порт 80 должен быть свободен. Укажи только адреса, которые реально принимают трафик сервера.

1. Скопируй `.env.prod.example` в `.env.prod`, ограничь права на файл. Укажи два разных HTTPS-адреса без путей, портов и завершающего слеша, контактный email и отдельные случайные секреты. При восстановлении томов сохрани пароли и секрет клиента. Проверь, что экспортированные переменные оболочки не переопределяют файл.
2. Проверь итоговую конфигурацию и выпусти один сертификат для обоих доменов. Команда `issue` принимает условия Let's Encrypt. Выполняй её только для своих доменов после ознакомления с [условиями](https://letsencrypt.org/repository/).
3. Запусти стек. Команды для Bash из корня репозитория приведены ниже.

```bash
prod=(docker compose --env-file .env.prod -f docker-compose.prod.yml)
"${prod[@]}" config -q
"${prod[@]}" run --rm --publish 80:80 certbot issue
"${prod[@]}" up --build -d --wait
"${prod[@]}" exec reverse-proxy nginx -t
"${prod[@]}" logs certbot
```

Certbot проверяет срок действия каждые 12 часов. При продлении он использует [webroot](https://eff-certbot.readthedocs.io/en/stable/using.html#webroot) через `/.well-known/acme-challenge/`. После реального выпуска проверь продление через тестовый сервер.

```bash
"${prod[@]}" run --rm --entrypoint certbot certbot renew --dry-run --webroot -w /var/www/acme
```

Том `certificates` подключён к Nginx только для чтения. После смены ссылки `fullchain.pem` в течение минуты выполняются `nginx -t` и плавная перезагрузка. HTTPS включает HSTS на год. Остальные HTTP-запросы перенаправляются на HTTPS с кодом 308. Храни резервные копии обеих БД и тома сертификатов в защищённом месте.

В production публикуются только 80 и 443. Для Grafana можно открыть SSH-туннель с рабочей станции на Linux-хост Docker. Узнай адрес на сервере и используй его во второй команде на рабочей станции.

```bash
docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "$("${prod[@]}" ps -q grafana)"
ssh -N -L 127.0.0.1:3001:IP_GRAFANA:3000 user@server
```

Открой http://localhost:3001. Для администрирования Keycloak запускай `"${prod[@]}" exec keycloak bash` через SSH и используй `/opt/keycloak/bin/kcadm.sh` с сервером `http://127.0.0.1:8080`. Административную учётную запись после первичной настройки замени постоянной с MFA.

## Перенос

Проекты `mycharacter` и `mycharacter-prod` по умолчанию используют разные тома. Для переноса останови запись, сделай резервные копии и восстанови **обе** базы в новом окружении. Не запускай два экземпляра на одних данных. До открытия доступа запусти только `"${prod[@]}" up -d --wait db keycloak`.

Keycloak пропускает повторный импорт существующего realm. Для обновления клиента `mycharacter-web` при действующих bootstrap-реквизитах выполни одну из команд.

```bash
# Dev
docker compose -f compose.dev.yaml exec -T keycloak bash -s < keycloak/sync-origins.sh
# Production
"${prod[@]}" exec -T keycloak bash -s < keycloak/sync-origins.sh
```

Скрипт заменяет списки redirect URI, web origins и адресов выхода. Проверь дополнительные адреса до запуска. В production останется только домен приложения. При другой учётной записи администратора обнови эти поля через Admin API. После изменения публичного адреса Keycloak пересобери frontend.

Игрок определяется парой `oidc_issuer` и `oidc_subject`. При смене issuer **только для того же восстановленного realm с прежними ID пользователей** обнови привязки через psql в игровой БД до первого входа. Подставь точные значения issuer из старого и нового discovery-документов. Для другого realm сначала подтверди соответствие пользователей вручную.

```sql
BEGIN;
UPDATE mc.players
SET oidc_issuer = :'new_issuer'
WHERE oidc_issuer = :'old_issuer' AND oidc_subject IS NOT NULL
RETURNING id;
```

Проверь список игроков в той же сессии и выполни `COMMIT;` либо `ROLLBACK;`. После запуска проверь вход и сохранённый прогресс существующего игрока.

## Сети и ограничения

Задай свободный префикс /24 переменной `PROXY_NETWORK_PREFIX`, если адреса пересекаются с VPN или другим стендом. Compose делит его на сети /28. У фронтенда есть общая сеть только с прокси. Отдельные сети обслуживают API, связь с античитом, внутреннюю авторизацию, каждую БД, мониторинг и статус Nginx. Keycloak доверяет [заголовкам прокси](https://www.keycloak.org/server/reverseproxy) только от адреса .6 в сети auth-edge. Nginx перезаписывает их по входящему соединению. Если перед сервером появится балансировщик, сначала настрой доверенные адреса реального клиента, иначе лимиты будут общими для его пользователей.

| Лимит на IP | Dev | Production | Допустимый всплеск |
| --- | --- | --- | --- |
| Запись в API | 5/с | 5/с | 10 |
| API | 30/с | 20/с | 40 |
| Отправка формы входа | 60/мин | 10/мин | 5 |
| Отправка регистрации | 30/мин | 5/мин | 3 |

Превышение даёт 429. Обновление токена и статика в эти лимиты не входят. Максимальный размер тела игрового запроса 8 КиБ, административного 64 КиБ, остальных запросов 1 МиБ. Перед масштабированием проверь настройки на реальной нагрузке с учётом общих IP. Ограничения античита на игрока действуют независимо.

## Метрики и журналы

Prometheus получает `stub_status` через nginx-exporter. В Grafana открой **MyCharacter · Nginx**. В JSON-журнале прокси есть IP, путь без query string, время ответа, статус, результат лимитера и идентификатор `X-Request-ID`. Ротация Docker сохраняет до пяти файлов по 10 МиБ. Заголовки, cookies и тело в access log не записываются.

Для поиска по журналам добавь `-f compose.logs.yml` последним файлом при управлении стеком.

```bash
docker compose -f compose.dev.yaml -f compose.logs.yml up -d --build --wait
# Для production
"${prod[@]}" -f compose.logs.yml up -d --build --wait
```

[Alloy](https://grafana.com/docs/alloy/latest/reference/components/loki/loki.source.syslog/) принимает копию записей по UDP и отправляет их в Loki. При сбоях доставка по UDP не гарантирована. Loki хранит записи семь дней. Ограничь доступ к журналам, поскольку они содержат IP. В Grafana Explore выбери Loki и запрос `{job="reverse-proxy"} | json | status = 429`.

Проверки на одноразовом стенде выполняй после запуска контейнеров. Тест игрока регистрирует пользователя и проверяет обновление токена. Проверку лимитов запускай последней, она временно исчерпывает лимит форм для твоего IP.

```bash
uv run tests/player_journey.py http://localhost:3000
python3 tests/monitoring.py
python3 tests/reverse_proxy.py --check-limits
```

Для TLS передай тесту прокси `--app https://app.example.org --auth https://auth.example.org` и при необходимости `--ca-file` с тестовым сертификатом.
