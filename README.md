# FLOW — «знания в движении»

Образовательная экосистема колледжа: расписание и курсы, задачи с проверкой преподавателем, заметки, чаты группы,
лента кампуса, календарь, экран «Прогресс» и «Помощник Флоу», который оценивает риск не успеть к дедлайну с помощью
ML-модели. Учебный проект для экзамена по ООП и базам данных.

> **Состояние репозитория.** В `main` находится бэкенд (Spring Boot), ML-часть (`ml/`) и документация.
> Фронтенд (React SPA) разрабатывается в ветке `feat/fe-core` и в `main` ещё не влит, поэтому стадия сборки
> фронтенда в `Dockerfile` и фронтенд-джоба в CI пока закомментированы (как включить: [docs/deploy.md](docs/deploy.md)).

## Стек

| Часть | Технологии |
| --- | --- |
| Бэкенд | Java 21, Spring Boot 4.2.0 (Web, Data JPA, Security + JWT HS256 через `oauth2-resource-server`, Validation, Actuator), springdoc-openapi 3.2.1, Maven Wrapper |
| База данных | PostgreSQL 16 (расширения `btree_gist`, `pg_trgm`), схема только через Flyway: 14 миграций `V1`–`V14`, `ddl-auto=validate` |
| Аналитика | Spring `JdbcClient` + нативный SQL (CTE, оконные функции, `generate_series`) |
| ML | Обучение офлайн в Python (`pandas`, `scikit-learn`, `skl2onnx`), инференс в Java через ONNX Runtime 1.29.0 |
| Тесты | JUnit 5, Mockito, AssertJ, Testcontainers (настоящая PostgreSQL), ArchUnit, JaCoCo (порог 70% строк по `domain` и `application`), Spotless |
| Деплой | Multi-stage `Dockerfile` (JRE на glibc, non-root), Docker Compose, GitHub Actions (verify, сборка образа, Trivy) |

## Модули бэкенда

Модульный монолит, пакет `app.flow`, внутри каждого модуля слои `api → application → domain ← infra`. Правила слоёв
и границ модулей проверяет ArchUnit (`backend/src/test/java/app/flow/architecture/`).

| Модуль | Что делает |
| --- | --- |
| `identity` | Пользователи и роли (студент, преподаватель, куратор, администратор), вход, JWT |
| `learning` | Группы, предметы, аудитории, курсы, расписание без накладок, материалы курса, журнал оплат |
| `tasks` | Личные, преподавательские и групповые задачи, статусы (State + триггер БД), оценивание (Strategy) |
| `analytics` | Экран «Прогресс»: нативный SQL по задачам и дедлайнам |
| `assistant` | «Помощник Флоу»: риск срыва дедлайна (ONNX-модель с запасным вариантом на правилах), план занятий |
| `notification` | Уведомления по доменным событиям после коммита |
| `dashboard` | Главный экран одним запросом (Facade) |
| `calendar` | События и общая лента времени (занятия, дедлайны, события) |
| `notes` | Личные заметки с поиском по подстроке (`pg_trgm`) |
| `community` | Чат группы и личные чаты (polling, без WebSocket) |
| `feed` | Лента постов, лайки, подписки, рекомендации авторов |
| `shared`, `config` | Общие ошибки (RFC 7807), порт событий, Security, OpenAPI, SPA fallback |
| `demo` | Демо-данные (только с профилем `demo`) |

## Быстрый старт (локально)

Нужны JDK 21 и Docker Desktop (на Windows с WSL2). Команды ниже для Windows PowerShell; в bash вместо `.\mvnw.cmd`
используйте `./mvnw`.

1. Создайте `.env` в корне из шаблона и задайте свой `JWT_SECRET` (не короче 32 байт; значения, начинающиеся с
   `change-me`, приложение отклоняет):

   ```powershell
   Copy-Item .env.example .env
   ```

   Если порт 5432 уже занят локальной PostgreSQL, поменяйте `DB_PORT` в `.env` (например, на `5433`).

2. Поднимите базу данных:

   ```powershell
   docker compose up -d db
   ```

3. Запустите бэкенд с профилем `local` (он читает `.env` из корня репозитория):

   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
   ```

4. Проверьте:
   - Swagger UI: <http://localhost:8080/swagger-ui.html>
   - OpenAPI: <http://localhost:8080/v3/api-docs>
   - Health: <http://localhost:8080/actuator/health>
   - Вход: `POST /api/auth/login`, все остальные запросы к `/api/**` с заголовком `Authorization: Bearer <token>`.

Первый администратор создаётся из `FLOW_ADMIN_EMAIL` и `FLOW_ADMIN_PASSWORD`, пока таблица `users` пуста.

## Запуск с демо-данными

Профиль `demo` при старте заполняет пустую базу небольшим колледжем: группа **D-23-2** с куратором, два
преподавателя, четыре студента, расписание на текущую неделю, материалы курсов, начисления и оплаты, задачи во всех
статусах (часть с оценками, часть «горящие»), заметки, посты и события календаря. Всё создаётся через обычные
сервисы, поэтому срабатывают те же проверки, триггеры и события: оценки риска и уведомления появляются сами.
Повторный запуск ничего не дублирует (если группа D-23-2 уже есть, заполнение пропускается).

**Локально** профиль `demo` добавляется к `local` (подключение к БД задаёт `local`):

```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local,demo"
```

или собранным JAR: `java -jar target/flow-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=local,demo`.

**В Docker** профиль задаётся переменной окружения, например в `.env.prod` для `docker-compose.prod.yml`
(подключение к БД там задают `SPRING_DATASOURCE_*`):

```dotenv
SPRING_PROFILES_ACTIVE=demo
```

### Демо-аккаунты

Пароль у всех демо-пользователей одинаковый: **`Demo12345!`**. Его можно заменить переменной окружения
`FLOW_DEMO_PASSWORD` (до первого запуска, пока демо-данных ещё нет).

| Email | Роль | Кто это |
| --- | --- | --- |
| `student@flow.edu` | Студент | Тимур Асанов, главный демо-студент: задачи во всех статусах, оценки, риски, заметки, частичная оплата (долг 30 000 KGS) |
| `student2@flow.edu`, `student3@flow.edu`, `student4@flow.edu` | Студенты | Одногруппники D-23-2 |
| `ivanova@flow.edu` | Преподаватель | Елена Иванова: «Базы данных», «ООП» (есть работы на проверке) |
| `petrov@flow.edu` | Преподаватель | Сергей Петров: «Математический анализ», «Английский язык» |
| `curator@flow.edu` | Куратор | Айгуль Садыкова, куратор группы D-23-2 |

Демо-администратора нет. Учтите, что `FLOW_ADMIN_*` срабатывает только на пустой таблице `users`, а порядок запуска
администратора и демо-сидера не зафиксирован: если демо-данные создадутся первыми, администратор не появится.
Надёжнее создать администратора на пустой базе одним запуском без профиля `demo`, а затем включить `demo`.

Все демо-данные синтетические.

## Тесты и проверки

```powershell
cd backend
.\mvnw.cmd spotless:apply   # форматирование
.\mvnw.cmd test             # быстрые юнит-тесты *Test: без Docker и Spring-контекста
.\mvnw.cmd verify           # всё: *Test + *IT на Testcontainers, ArchUnit, Spotless, порог JaCoCo
```

- Отчёт о покрытии: `backend/target/site/jacoco/index.html`. Порог задаётся свойством `jacoco.minimum` в
  `backend/pom.xml` (сейчас `0.70` по строкам в пакетах `domain` и `application`).
- `OnnxRiskScorerGoldenTest` сверяет Java-инференс с Python на `ml/golden/golden.json`. Если нативная библиотека
  ONNX Runtime на машине не загружается (такое бывает на Windows), его можно исключить локально:
  `.\mvnw.cmd verify "-Dtest=!OnnxRiskScorerGoldenTest" "-Dit.test=!OnnxRiskScorerGoldenTest"`. В CI (Linux) он
  выполняется. Само приложение в этом случае не падает и считает риск по правилам.
- CI (`.github/workflows/ci.yml`) на каждый PR в `main`: `./mvnw verify`, затем сборка Docker-образа и сканирование
  Trivy.

## Продакшн-сборка

Один контейнер, один URL: Spring Boot отдаёт и API (`/api/**`), и статику фронтенда.

```bash
cp .env.prod.example .env.prod   # заполнить секреты
docker compose -f docker-compose.prod.yml --env-file .env.prod up --build -d
```

Деплой на Railway/Render, переменные окружения и healthcheck описаны в [docs/deploy.md](docs/deploy.md).

## ML (оценка риска срыва дедлайна)

Обучение модели выполняется офлайн в Python (`scikit-learn` + `skl2onnx`), а инференс на продакшене работает внутри
Java-бэкенда через ONNX Runtime (`backend/src/main/resources/models/risk.onnx`; при отсутствии модели или ошибке
инференса включается rule-based fallback). **Модель обучена на синтетических данных** (`ml/generate.py`),
воспроизводящих схему признаков представления `v_task_features`. Сравнивались три модели (логистическая регрессия,
случайный лес, градиентный бустинг), победитель выбран по ROC-AUC на тестовой выборке. Подробности по запуску,
метрикам и важным признакам в [ml/README.md](ml/README.md).

## Документация

| Файл | О чём |
| --- | --- |
| [docs/architecture.md](docs/architecture.md) | Архитектура: модули и их связи, слои и правила ArchUnit, ООП-иерархии и паттерны, ML-пайплайн, безопасность и DevOps |
| [docs/db.md](docs/db.md) | База данных: ER-диаграмма, 3НФ и целостность, политики `ON DELETE`, триггеры, `EXCLUDE`, представления, индексы |
| [docs/deploy.md](docs/deploy.md) | Деплой: PaaS (Railway/Render), `docker-compose.prod.yml`, включение фронтенда в Dockerfile и CI |
| [ml/README.md](ml/README.md) | ML: генерация синтетических данных, обучение, метрики моделей, экспорт в ONNX |
| [docs/design/](docs/design/) | Макеты экранов (дашборд, задачи, обучение, заметки, сообщество, лента, вход) |
| [CLAUDE.md](CLAUDE.md) | Правила разработки: стек, архитектурные ограничения, соглашения по тестам и Definition of Done |
