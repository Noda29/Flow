# FLOW — «знания в движении»

[![CI](https://github.com/Noda29/Flow/actions/workflows/ci.yml/badge.svg)](https://github.com/Noda29/Flow/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Noda29/Flow)](https://github.com/Noda29/Flow/releases/latest)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F)
![React](https://img.shields.io/badge/React-19-61DAFB)
![TypeScript](https://img.shields.io/badge/TypeScript-3178C6)
![Flutter](https://img.shields.io/badge/Flutter-3.50-02569B)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-336791)
![ONNX Runtime](https://img.shields.io/badge/ONNX%20Runtime-1.29-005CED)

Образовательная экосистема колледжа: расписание и курсы, задачи с проверкой преподавателем, заметки, чаты группы,
лента кампуса, календарь, экран «Прогресс» и «Помощник Флоу», который оценивает риск не успеть к дедлайну с помощью
ML-модели. Учебный проект для экзамена по ООП и базам данных.

**Живой стенд:** <https://flow-production-4705c5c8.up.railway.app> (сайт устанавливается как PWA).
**Мобильное приложение (Android APK):** [последний релиз](https://github.com/Noda29/Flow/releases/latest).

> **Состояние репозитория.** В `main` всё приложение: бэкенд (`backend/`, Spring Boot), сайт (`frontend/`, React SPA,
> устанавливается как PWA), мобильное приложение для iOS и Android (`mobile/`, Flutter), ML-часть (`ml/`) и
> документация. Все три клиента работают с одним API. Все данные на стенде синтетические.

## Ключевые возможности

- **Веб (PWA) и Flutter-приложение (Android APK)** с одним API: один и тот же бэкенд, одни и те же данные.
- **Четыре роли:** студент, преподаватель, куратор, администратор; права проверяются на бэкенде.
- **Три языка интерфейса:** русский, английский, кыргызский (RU / EN / KG), включая ответы помощника.
- **ML-оценка риска срыва дедлайна:** модель `risk.onnx` работает внутри Java через ONNX Runtime, показывает понятные
  причины риска, при сбое переключается на правила.
- **«Радар рисков» куратора:** ML-риск, посещаемость и долг по каждому студенту группы.
- **Посещаемость:** процент считается из отметок по занятиям.
- **GPA по шкале 4.0** и оценивание по заменяемым стратегиям.
- **Экспорт расписания в `.ics`** (RFC 5545) для Google Календаря и Outlook.
- Расписание без накладок аудиторий (`EXCLUDE USING gist`), задачи со статусами (State + триггер БД), уведомления,
  заметки, чаты группы, лента кампуса.

## Попробовать

Пароль у всех демо-аккаунтов общий: `Demo12345!` (задаётся переменной `FLOW_DEMO_PASSWORD`, на другом стенде может
отличаться). Полный список аккаунтов: раздел [«Демо-данные»](#демо-данные).

| Роль | Email | Что смотреть |
| --- | --- | --- |
| Студент | `student@flow.edu` | риски ML, горящие дедлайны, долг по оплате, GPA |
| Преподаватель | `aidar@flow.edu` | задачи и проверка работ, оценки, посещаемость |
| Куратор | `curator@flow.edu` | «Радар рисков» группы D-23-2 |

## Скачать и посмотреть

- **Android APK:** [releases/latest](https://github.com/Noda29/Flow/releases/latest)
  (прямая ссылка: [app-release.apk](https://github.com/Noda29/Flow/releases/download/v1.0.0/app-release.apk)).
  APK подписан debug-ключом, поэтому Android при установке покажет предупреждение.
- **Демо-видео:** _ссылка будет добавлена_

## Документация

[Архитектура](docs/architecture.md) · [База данных](docs/db.md) · [Деплой](docs/deploy.md) · [ML](ml/README.md)

## Стек

| Часть | Технологии |
| --- | --- |
| Бэкенд | Java 21, Spring Boot 4.2.0 (Web, Data JPA, Security + JWT HS256 через `oauth2-resource-server`, Validation, Actuator), springdoc-openapi 3.2.1, Maven Wrapper |
| База данных | PostgreSQL 16 (расширения `btree_gist`, `pg_trgm`), схема только через Flyway: 23 миграции `V1`–`V23` (последняя: `V23__add_submission_to_task_assignments`, ссылка и комментарий к сдаче), `ddl-auto=validate` |
| Сайт | React 19, TypeScript, Vite, Tailwind CSS, TanStack Query, React Router, Recharts, клиент API генерируется из OpenAPI (orval), PWA (`vite-plugin-pwa`), локализация RU/EN/KG (свой словарь, ответы Помощника переводятся на клиенте), Vitest, oxlint |
| Мобильное приложение | Flutter (Dart 3.14), Riverpod, go_router, dio, fl_chart, `flutter_secure_storage` для токена; без кодогенерации |
| Аналитика | Spring `JdbcClient` + нативный SQL (CTE, оконные функции, `generate_series`) |
| ML | Обучение офлайн в Python (`pandas`, `scikit-learn`, `skl2onnx`), инференс в Java через ONNX Runtime 1.29.0 |
| Тесты | JUnit 5, Mockito, AssertJ, Testcontainers (настоящая PostgreSQL), ArchUnit, JaCoCo (порог 70% строк по `domain` и `application`), Spotless; Vitest на сайте; `flutter test` в мобильном приложении |
| Деплой | Multi-stage `Dockerfile` (JRE на glibc, non-root), Docker Compose, GitHub Actions (verify, сборка образа, Trivy) |

## Модули бэкенда

Модульный монолит, пакет `app.flow`, внутри каждого модуля слои `api → application → domain ← infra`. Правила слоёв
и границ модулей проверяет ArchUnit (`backend/src/test/java/app/flow/architecture/`).

| Модуль | Что делает |
| --- | --- |
| `identity` | Пользователи и роли (студент, преподаватель, куратор, администратор), вход, JWT |
| `learning` | Группы, предметы, аудитории, курсы, расписание без накладок, посещаемость (процент считается из отметок), материалы курса, журнал оплат |
| `tasks` | Личные, преподавательские и групповые задачи, статусы (State + триггер БД), сдача на проверку со ссылкой на работу и комментарием, оценивание (Strategy), GPA по шкале 4.0 (`GpaScale` → `FourPointGpaScale`) |
| `analytics` | Экран «Прогресс»: нативный SQL по задачам и дедлайнам |
| `assistant` | «Помощник Флоу»: риск срыва дедлайна (ONNX-модель с запасным вариантом на правилах; устаревшие оценки пересчитываются по расписанию раз в 4 часа) с понятными причинами риска, план занятий, «Радар рисков» для куратора и администратора (ML-риск, посещаемость и долг по каждому студенту группы) |
| `notification` | Уведомления по доменным событиям после коммита (новая задача, сдача и проверка работы, оценка, высокий риск, личное сообщение, комментарий к посту) и по расписанию («Скоро дедлайн» раз в час, без дублей) |
| `dashboard` | Главный экран одним запросом (Facade) |
| `calendar` | События и общая лента времени (занятия, дедлайны, события), экспорт в `.ics` (RFC 5545) для Google Календаря и Outlook |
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

Первый администратор создаётся при старте из `FLOW_ADMIN_EMAIL` и `FLOW_ADMIN_PASSWORD`, если в базе ещё нет ни
одного пользователя с ролью `ADMIN` (проверка `existsByRole(ADMIN)`, порядок относительно демо-сидера не важен).

## Сайт и мобильное приложение локально

**Сайт** (нужен Node 22; запросы к `/api` dev-сервер Vite проксирует на `http://localhost:8080`):

```bash
cd frontend
npm ci
npm run dev       # http://localhost:5173
npm run gen:api   # перегенерировать клиент API из OpenAPI (бэкенд должен быть запущен)
```

**Мобильное приложение** (нужен Flutter 3.50). По умолчанию оно обращается к рабочему стенду на Railway; для
локального бэкенда адрес задаётся при запуске:

```bash
cd mobile
flutter pub get
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080   # эмулятор Android; телефон: http://<IP ноутбука>:8080
```

Правила мобильной части (структура фич, замороженные файлы, тесты): [mobile/CLAUDE.md](mobile/CLAUDE.md).

## Запуск с демо-данными

Профиль `demo` при старте заполняет пустую базу небольшим колледжем: группа **D-23-2** с куратором, три
преподавателя, восемь студентов, расписание на шесть недель (неделя до текущей, текущая и четыре после), материалы курсов, начисления и оплаты, задачи во всех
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

Список демо-аккаунтов и что каждый показывает: в разделе [«Демо-данные»](#демо-данные).

Демо-администратора нет: администратор создаётся из `FLOW_ADMIN_EMAIL` / `FLOW_ADMIN_PASSWORD`, если в базе ещё нет
ни одного `ADMIN`. Это срабатывает и вместе с профилем `demo`, в любом порядке относительно демо-сидера.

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
- CI (`.github/workflows/ci.yml`) на каждый PR и push в `main`, четыре джобы:
  - **Backend verify**: `./mvnw verify` (юнит + `*IT` на Testcontainers, ArchUnit, Spotless, порог JaCoCo);
  - **Frontend lint, test, build**: `npm run lint`, `npm test`, `npm run build`;
  - **Mobile analyze, test**: `flutter analyze`, `flutter test`;
  - **Docker build**: после зелёных backend и frontend собирает образ и сканирует его Trivy.
- Release-APK собирается вручную workflow `.github/workflows/build-apk.yml`.

## Продакшн-сборка

Один контейнер, один URL: Spring Boot отдаёт и API (`/api/**`), и статику фронтенда.

```bash
cp .env.prod.example .env.prod   # заполнить секреты
docker compose -f docker-compose.prod.yml --env-file .env.prod up --build -d
```

Деплой на Railway/Render, переменные окружения и healthcheck описаны в [docs/deploy.md](docs/deploy.md).

## Демо-данные

Профиль `demo` (`SPRING_PROFILES_ACTIVE=demo`) при первом запуске на пустой БД создаёт группу **D-23-2** с расписанием на шесть недель (от недели до текущей до четырёх недель вперёд), задачами, оценками, заметками, постами и событиями (`app.flow.demo.DemoDataSeeder`). Все данные синтетические. Пароль у всех демо-пользователей общий: переменная `FLOW_DEMO_PASSWORD` (по умолчанию `Demo12345!`; на публичном стенде задайте своё значение до первого запуска: пароль применяется
только при заполнении базы). Администратор создаётся отдельно из `FLOW_ADMIN_EMAIL` / `FLOW_ADMIN_PASSWORD`, если в базе
ещё нет ни одного `ADMIN`.

Вход защищён от перебора: после 10 неудачных попыток за 5 минут с одного адреса для одного email сервер отвечает
`429 Too Many Requests` (настройки `flow.security.login-throttle.*`).

| Роль | Email | ФИО | Что показывает |
|---|---|---|---|
| Куратор | curator@flow.edu | Нуриза Эльбакиева | куратор группы D-23-2 |
| Преподаватель | aidar@flow.edu | Айдар Асакеев | Базы данных, ООП (кафедра ИТ) |
| Преподаватель | petrov@flow.edu | Сергей Петров | Математический анализ |
| Преподаватель | ivanova@flow.edu | Елена Иванова | Английский язык |
| Студент | student@flow.edu | Тимур Асанов | основной демо-студент: риски ML, горящие дедлайны, долг по оплате |
| Студент | student2@flow.edu | Айпери Токтогулова | смешанные оценки |
| Студент | student3@flow.edu | Нурлан Жумабеков | смешанные оценки |
| Студент | student4@flow.edu | Мария Ким | смешанные оценки |
| Студент | eldar@flow.edu | Карыпбеков Эльдар | 100 баллов по всем предметам |
| Студент | begaim@flow.edu | Абдуллаева Бегаим | 100 баллов по всем предметам |
| Студент | daudbek@flow.edu | Умурзаков Даудбек | 100 баллов по всем предметам |
| Студент | azamat@flow.edu | Данияров Азамат | 100 баллов по всем предметам |

Сидер идемпотентен: если группа D-23-2 уже есть, он ничего не делает. Поэтому на уже засеянной БД изменения состава демо-данных появятся только после её пересоздания.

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
| [docs/deploy.md](docs/deploy.md) | Деплой: PaaS (Railway/Render), `docker-compose.prod.yml`, сборка сайта внутри образа, джобы CI |
| [ml/README.md](ml/README.md) | ML: генерация синтетических данных, обучение, метрики моделей, экспорт в ONNX |
| [docs/design/](docs/design/) | Макеты экранов (дашборд, задачи, обучение, заметки, сообщество, лента, вход) |
| [CLAUDE.md](CLAUDE.md) | Правила разработки: стек, архитектурные ограничения, соглашения по тестам и Definition of Done |
