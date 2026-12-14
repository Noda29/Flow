# Деплой FLOW

Документ описывает продакшн-сборку и деплой FLOW. В продакшне проект работает по схеме **один контейнер — один URL**: собранный фронтенд упаковывается внутрь Spring Boot JAR (`src/main/resources/static`) и раздаётся с того же домена, что и `/api/**`.

Автоматическая проверка сборки настроена в [.github/workflows/ci.yml](../.github/workflows/ci.yml): на каждый PR и push в `main` сначала выполняется `Backend verify` (`./mvnw verify`), а затем `Docker build` (сборка `./Dockerfile`). Джоба `frontend` подготовлена, но закомментирована до мержа фронтенда (см. раздел 4).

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
| `FLOW_ADMIN_EMAIL` | При первом запуске | Email первого администратора (создаётся только если таблица `users` пуста). |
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

## 3. Как включить сборку фронтенда в `Dockerfile`

Сейчас в [Dockerfile](../Dockerfile) стадия сборки React закомментирована, так как папки `frontend/` ещё нет в `main`. Когда фронтенд будет влит в `main` (в корне появятся `frontend/package.json` и `frontend/package-lock.json`):

1. Откройте [Dockerfile](../Dockerfile) и раскомментируйте **стадию 1 (`frontend`)**:

   ```dockerfile
   # --- 1. Frontend: frontend/ -> dist ------------------------------------------------------------------------------
   FROM node:22-alpine AS frontend
   WORKDIR /app/frontend
   COPY frontend/package.json frontend/package-lock.json ./
   RUN npm ci
   COPY frontend/ ./
   RUN npm run build
   ```

2. В **стадии 2 (`backend`)** раскомментируйте копирование собранной статики в ресурсы Spring Boot:

   ```dockerfile
   COPY --from=frontend /app/frontend/dist src/main/resources/static
   ```

3. Удалите оба комментария `# TODO: uncomment when frontend/ is merged.` и проверьте сборку локально:

   ```bash
   docker build -t flow .
   ```

4. После запуска контейнера убедитесь, что корень `/` отдаёт `index.html`, переходы по SPA-маршрутам (например, `/tasks`) работают при обновлении страницы, а запросы к `/api/**` и `/actuator/health` продолжают отвечать как раньше.

5. Проверьте PWA-манифест: он должен отдаваться как файл (без пересылки на `index.html`) с правильным типом:

   ```bash
   curl -sI http://localhost:8080/manifest.webmanifest
   # Content-Type: application/manifest+json
   ```

   Тип для расширения `webmanifest` регистрирует `WebServerConfig` (стандартные MIME-маппинги Spring Boot его не знают), поведение закреплено тестом `PwaManifestIT`.

## 4. Как включить фронтенд-джобу в CI

В [.github/workflows/ci.yml](../.github/workflows/ci.yml) джоба `frontend` (Node 22, кэш npm, `working-directory: frontend`, шаги `npm ci` → `npm run lint` → `npm test` → `npm run build`) лежит закомментированной, так как без папки `frontend/` она бы падала. После мержа `feat/fe-core` в `main`:

1. Раскомментируйте блок `frontend:` и удалите комментарий `# TODO: uncomment when feat/fe-core ...`.
2. Замените `actions/setup-node@<commit-sha>` на полный SHA коммита актуального релиза (тег оставьте в комментарии), как у остальных actions.
3. Добавьте `frontend` в зависимости сборки образа: `needs: [backend, frontend]` у джобы `docker-build`.
4. Сделайте `Frontend lint, test, build` обязательной проверкой в правилах защиты ветки `main` на GitHub.
