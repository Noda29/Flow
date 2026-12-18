# Деплой FLOW

Документ описывает продакшн-сборку и деплой FLOW. В продакшне проект работает по схеме **один контейнер — один URL**: собранный фронтенд упаковывается внутрь Spring Boot JAR (`src/main/resources/static`) и раздаётся с того же домена, что и `/api/**`.

Автоматическая проверка сборки настроена в [.github/workflows/ci.yml](../.github/workflows/ci.yml): на каждый PR и push в `main` параллельно выполняются `Backend verify` (`./mvnw verify`) и `Frontend lint, test, build` (`npm run lint`, `npm test`, `npm run build`), а после того как обе джобы зелёные, выполняется `Docker build` (сборка `./Dockerfile` и скан образа Trivy). Подробности в разделе 4.

---

## 1. Деплой на PaaS (Railway или Render)

PaaS сам выдаёт HTTPS-сертификат и домен, поэтому отдельный reverse proxy (Caddy/Nginx) не требуется.

### Шаг 1. Подключение репозитория
- **Railway:** `New Project` → `Deploy from GitHub repo` → выбрать репозиторий `Flow`, ветку `main`. Railway автоматически определит `Dockerfile` в корне.
- **Render:** `New +` → `Web Service` → подключить GitHub-репозиторий `Flow`, ветку `main`, окружение `Docker` (путь к `Dockerfile`: `./Dockerfile`).

### Шаг 2. Добавление PostgreSQL 16
- **Railway:** `New` → `Database` → `Add PostgreSQL` (убедиться, что используется PostgreSQL 16).
- **Render:** `New +` → `PostgreSQL` (версия `16`), подключить в том же регионе, что и Web Service.

Миграции схемы и расширений (`btree_gist`, `pg_trgm`) применяются автоматически при старте приложения через **Flyway** (`spring.flyway.enabled=true`).

### Шаг 3. Обязательные переменные окружения
Полный шаблон хранится в [.env.prod.example](../.env.prod.example). В панели Variables / Environment сервиса задайте:

| Переменная | Обязательна | Описание и пример |
| --- | --- | --- |
| `PORT` | Да (для PaaS) | `8080` — указывает роутеру Railway/Render порт контейнера (`EXPOSE 8080`). Если платформа сама назначает другой порт, дополнительно передайте `SERVER_PORT` с тем же значением, так как Spring Boot читает `SERVER_PORT`. |
| `SPRING_DATASOURCE_URL` | Да | JDBC-строка подключения: `jdbc:postgresql://<host>:<port>/<db>`. **Важно:** PaaS часто выдаёт `DATABASE_URL` в формате `postgresql://...`, для Spring Boot нужен именно префикс `jdbc:postgresql://` без логина/пароля в URL. |
| `SPRING_DATASOURCE_USERNAME` | Да | Пользователь БД из сервиса PostgreSQL. |
| `SPRING_DATASOURCE_PASSWORD` | Да | Пароль БД из сервиса PostgreSQL. |
| `JWT_SECRET` | Да | Ключ подписи HS256 (минимум 32 байта). Сгенерировать: `openssl rand -base64 64`. Никогда не коммитить в Git. |
| `FLOW_ADMIN_EMAIL` | При первом запуске | Email первого администратора (создаётся, если в базе ещё нет ни одного `ADMIN`). |
| `FLOW_ADMIN_PASSWORD` | При первом запуске | Пароль первого администратора (минимум 8 символов). |

> **Примечание про CORS (`CORS_ALLOWED_ORIGINS`):** по архитектуре FLOW CORS на бэкенде не включается и переменная `CORS_ALLOWED_ORIGINS` не используется, так как статика React и REST API `/api/**` отдаются из одного контейнера на одном домене. Если когда-либо фронт будет вынесен на отдельный домен, настройку CORS потребуется явно добавить в `SecurityConfig`.

### Шаг 4. Healthcheck и проверка после деплоя
В настройках сервиса (Railway → `Settings → Healthcheck Path`, Render → `Health Check Path`) укажите:

```text
/actuator/health
```

После завершения деплоя проверьте, что сервис поднялся и подключился к PostgreSQL:

```bash
curl -fsS https://<ваш-домен>/actuator/health
```

Ожидаемый ответ — HTTP `200 OK` с телом:

```json
{"status":"UP"}
```

Детали проверки и остальные эндпоинты Actuator намеренно скрыты в `application.yml` (`show-details: never`, открыт только `health`).

---

## 2. Локальная проверка прод-сборки через `docker-compose.prod.yml`

Конфигурация [docker-compose.prod.yml](../docker-compose.prod.yml) поднимает связку `postgres:16-alpine` (без проброса порта `5432` наружу, с volume `flow_prod_pgdata` и лимитом `512m`) + `app` (из `./Dockerfile`, лимит `768m`, порт `${APP_PORT:-8080}:8080`).

1. Создайте `.env.prod` из шаблона (файл `.env.prod` игнорируется `.gitignore` и `.dockerignore` — в Git и Docker-образ он не попадёт):

   **PowerShell (Windows):**
   ```powershell
   Copy-Item .env.prod.example .env.prod
   ```

   **bash / zsh:**
   ```bash
   cp .env.prod.example .env.prod
   ```

2. Откройте `.env.prod` и замените плейсхолдеры `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET` (сгенерируйте через `openssl rand -base64 64`) и `FLOW_ADMIN_PASSWORD` на реальные значения. Если `JWT_SECRET` или `FLOW_ADMIN_PASSWORD` всё ещё начинаются с `change-me`, приложение намеренно не стартует.

> **Важно:** флаг `--env-file .env.prod` нужен в **каждой** команде `docker compose -f docker-compose.prod.yml ...` (`up`, `ps`, `logs`, `down`). Без него Compose ищет переменные в `.env`, а не в `.env.prod`, и останавливается с ошибкой `required variable SPRING_DATASOURCE_PASSWORD is missing`.

3. Соберите и запустите стек:

   ```bash
   docker compose -f docker-compose.prod.yml --env-file .env.prod up --build -d
   ```

4. Проверьте статус контейнеров (оба должны перейти в состояние `healthy`) и health-эндпоинт:

   ```bash
   docker compose -f docker-compose.prod.yml --env-file .env.prod ps
   curl -fsS http://localhost:8080/actuator/health
   ```

5. Просмотр логов и остановка:

   ```bash
   docker compose -f docker-compose.prod.yml --env-file .env.prod logs -f app
   docker compose -f docker-compose.prod.yml --env-file .env.prod down
   ```

   *(Чтобы удалить ещё и локальный том БД `flow_prod_pgdata`, используйте `down -v`.)*

---

## 3. Сборка образа: фронтенд внутри JAR

[Dockerfile](../Dockerfile) собирает образ в три стадии:

1. **`frontend`** (`node:22-alpine`): `npm ci` по `frontend/package-lock.json`, затем `npm run build` (`tsc -b && vite build`). Результат — статика в `/app/frontend/dist`. Alpine здесь допустим: из этой стадии в итоговый образ попадают только статические файлы.
2. **`backend`** (`eclipse-temurin` JDK, Ubuntu Noble): собранная статика копируется в ресурсы Spring Boot, после чего собирается JAR:

   ```dockerfile
   COPY --from=frontend /app/frontend/dist src/main/resources/static
   ```

3. **Runtime** (`eclipse-temurin` JRE на glibc, так как нативная библиотека ONNX Runtime не загружается на musl/Alpine): в образе только `app.jar`, процесс работает от непривилегированного пользователя `flow`.

`node_modules` и `dist` исключены в [.dockerignore](../.dockerignore), поэтому в контексте сборки не оказываются локальные артефакты с Windows: зависимости всегда ставятся заново внутри контейнера.

Проверка локально:

1. Соберите образ из корня репозитория:

   ```bash
   docker build -t flow .
   ```

2. После запуска контейнера убедитесь, что корень `/` отдаёт `index.html`, переходы по SPA-маршрутам (например, `/tasks`) работают при обновлении страницы, а запросы к `/api/**` и `/actuator/health` продолжают отвечать как раньше.

3. Проверьте PWA-манифест: он должен отдаваться как файл (без пересылки на `index.html`) с правильным типом:

   ```bash
   curl -sI http://localhost:8080/manifest.webmanifest
   # Content-Type: application/manifest+json
   ```

   Тип для расширения `webmanifest` регистрирует `WebServerConfig` (стандартные MIME-маппинги Spring Boot его не знают), поведение закреплено тестом `PwaManifestIT`.

## 4. CI: джобы и порядок

В [.github/workflows/ci.yml](../.github/workflows/ci.yml) четыре джобы:

| Джоба | Что делает |
| --- | --- |
| `Backend verify` | `./mvnw verify`: юнит- и интеграционные тесты (Testcontainers), ArchUnit, Spotless, JaCoCo. |
| `Frontend lint, test, build` | Node 22 (как в стадии `frontend` Dockerfile), кэш npm, `working-directory: frontend`: `npm ci` → `npm run lint` (oxlint) → `npm test` (vitest) → `npm run build` (`tsc -b && vite build`). |
| `Mobile analyze, test` | Flutter 3.50.3, `working-directory: mobile`: `flutter pub get` → `flutter analyze` → `flutter test`. |
| `Docker build` | `needs: [backend, frontend]`: запускается только после двух зелёных джоб, собирает `./Dockerfile` без публикации и сканирует образ Trivy (падает на CRITICAL-уязвимостях, для которых уже есть исправление). |

Все сторонние actions, включая `actions/setup-node`, закреплены полным SHA коммита (тег указан в комментарии). При обновлении SHA и комментарий меняются вместе.

Чтобы CI действительно блокировал мерж, в правилах защиты ветки `main` на GitHub (`Settings → Branches` / `Rules`) обязательными проверками должны быть отмечены все четыре джобы, включая `Frontend lint, test, build` и `Mobile analyze, test`. Это настройка репозитория, а не файла, её нужно включить вручную.
