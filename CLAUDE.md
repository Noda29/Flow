# CLAUDE.md — FLOW («знания в движении»)

Образовательная экосистема колледжа: LMS, задачи, заметки, чаты, лента кампуса, аналитика прогресса и ML-оценка риска срыва дедлайнов. Учебный проект для финального экзамена (ООП \+ Базы данных). **Дедлайн: 4 недели.** Приоритет: работающий, протестированный, задеплоенный проект, а не широта.

Общение с пользователем: по-русски. Идентификаторы, коммиты и комментарии в коде: по-английски. Тексты интерфейса: по-русски.

## Стек (не менять без запроса)

- Backend: Java 21, Spring Boot (версия зафиксирована в `backend/pom.xml`, не понижать), Maven Wrapper, Spring Web, Spring Data JPA, Spring Security (JWT, HS256, `oauth2-resource-server`, без внешних IdP), Validation, Flyway, springdoc-openapi.  
- Аналитика: Spring `JdbcClient` \+ нативный SQL (только чтение).  
- БД: PostgreSQL 16 (расширения `btree_gist`, `pg_trgm`).  
- Frontend: React \+ TypeScript \+ Vite, Tailwind, shadcn/ui, TanStack Query, Recharts, TS-клиент генерируется из OpenAPI (orval).  
- ML: обучение в Python (`ml/`, pandas \+ scikit-learn \+ skl2onnx), инференс в Java через ONNX Runtime. Python в проде нет.  
- Тесты: JUnit 5, Mockito, AssertJ, Testcontainers (PostgreSQL), ArchUnit, JaCoCo; Vitest.  
- Деплой: multi-stage Dockerfile (сборка фронта → JAR со статикой), Docker Compose, GitHub Actions.

## Структура репозитория

```
flow/
├── CLAUDE.md
├── docs/            # design/*.png (макеты), ER, classes, ADR, питч
├── backend/         # Spring Boot, пакет app.flow
├── frontend/        # React SPA
├── ml/              # train.py, reports/, golden/
├── Dockerfile, docker-compose.yml
└── .github/workflows/
```

## Команды

- Backend: `cd backend && ./mvnw verify` (формат, тесты, ArchUnit, JaCoCo). Запуск: `./mvnw spring-boot:run -Dspring-boot.run.profiles=local`  
- БД локально: `docker compose up -d db`  
- Frontend: `cd frontend && npm run dev | build | lint | test`; клиент API: `npm run gen:api` (из `/v3/api-docs`)  
- ML: `cd ml && python train.py` → `reports/metrics.json`, `backend/src/main/resources/models/risk.onnx`, `ml/golden/golden.json`  
- **Перед каждым коммитом зелёные `./mvnw verify` и `npm run lint && npm run build`.**

## Архитектура (жёсткие правила; ArchUnit проверяет автоматически)

- Модульный монолит, package-by-feature: `identity, learning, tasks, analytics, assistant, notification, notes, community, feed, calendar, dashboard`, плюс `shared` и `config`.  
- Внутри фичи: `api → application → domain ← infra`.  
  - `api`: контроллеры и DTO (**только `record`**), без бизнес-логики.  
  - `application`: сервисы-оркестраторы, `@Transactional` здесь.  
  - `domain`: сущности с поведением, value-объекты, стратегии, порты. **Не импортирует `org.springframework`** (кроме аннотаций `jakarta.persistence`) и не зависит от `api`.  
  - `infra`: репозитории, ONNX, файловое хранилище, адаптеры портов.  
- Модули не лезут в чужие `infra` и репозитории: только публичные интерфейсы `application` или доменные события.  
- Внедрение зависимостей только через конструктор. Никаких `@Autowired` на полях.  
- Сущности: **без `@Data`, без публичных сеттеров**, инварианты в конструкторах и методах поведения. Доступ к полям JPA через поля.  
- Без `System.out`, использовать SLF4J. Без `Optional` в полях и параметрах. Время только через `Clock`.  
- Ошибки: единый `@RestControllerAdvice`, формат RFC 7807 (`ProblemDetail`). Пагинация списков: `page`, `size`.

## Паттерны (должны остаться видимыми в коде, на них будет защита)

- **Наследование/полиморфизм:** `abstract User` → `Student | Teacher | Curator | Admin`; `abstract Task` → `PersonalTask | TeacherTask | GroupTask`; `Lesson` → `Lecture | Practice | LabWork | ExamLesson`. Не заменять `if/switch` по типу в сервисах: логика живёт в подтипах.  
- **State:** `TaskStatus` (enum с `next()` и `transitionTo()`); та же матрица переходов в триггере БД.  
- **Strategy:** `GradingStrategy` (Weighted/Simple/BestN), `RiskScorer` (RuleBased/Onnx), `PlanningStrategy`, `AuthorRecommendationStrategy`.  
- **Observer:** доменные события через порт `DomainEventPublisher`; слушатели `@TransactionalEventListener(AFTER_COMMIT)` (уведомления, пересчёт риска).  
- **Factory:** `TaskFactory`, `NotificationFactory`, `ChatFactory`. **Facade:** `DashboardFacade`. **Command:** `AssistantAction` (`List<AssistantAction>` инжектируется Spring). **Decorator:** `FallbackRiskScorer`.  
- Новое поведение добавляется новым классом, а не правкой существующего (OCP).

## База данных

- Только Flyway: `backend/src/main/resources/db/migration/V{n}__{desc}.sql`. **Применённые миграции не редактировать**, только новые.  
- `spring.jpa.hibernate.ddl-auto=validate`. Схема 3НФ, имена `snake_case`, таблицы во множественном числе, FK всегда с явным `ON DELETE`.  
- Обязательно в схеме: `EXCLUDE USING gist` для аудиторий, триггер статусов задач с историей, `trg_set_updated_at`, views `v_calendar_items` и `v_task_features`, индексы из `docs/db.md`.  
- Аналитические запросы: только `analytics/infra`, нативный SQL (CTE и оконные функции), параметры именованные. Каждый запрос покрыт интеграционным тестом на Testcontainers с известными данными.  
- Группировки по датам учитывают часовой пояс (`:tz` из конфигурации).

## ML (single source of truth для признаков)

- Признаки берём **только** из view `v_task_features`: и `ml/train.py`, и Java-инференс читают её. Порядок и состав признаков фиксирован в `ml/features.json` и в Java-константе. При изменении меняем оба и обновляем golden-файл.  
- Экспорт в ONNX: `zipmap=False`. Модель в `src/main/resources/models/`.  
- **Обязателен золотой тест:** `OnnxRiskScorer` даёт те же вероятности, что Python на `ml/golden/golden.json` (эпсилон 1e-4).  
- Если файла модели нет или инференс упал, `FallbackRiskScorer` переключается на `RuleBasedRiskScorer`. Приложение не падает.  
- Данные синтетические (генератор в `backend` seed или `ml/generate.py`): это явно указано в README и питче.

## Frontend

- Макеты в `docs/design/*.png`: **перед вёрсткой экрана смотри соответствующий файл.** Сохраняй палитру (фиолетовый акцент), скругления, мягкий градиент фона, карточки, сайдбар и топбар. Токены в `tailwind.config` и CSS-переменных.  
- Данные только через сгенерированный клиент и TanStack Query. Ручных `fetch` нет. Типы не дублировать.  
- Обязательные состояния каждого экрана: загрузка (skeleton), пусто, ошибка. Адаптивность от 360 px.  
- Исправляй ошибки макетов (дубли карточек, «17 из 5») при реализации.  
- Статика фронта раздаётся Spring Boot. Один контейнер, один URL, CORS не нужен.

## Скоуп (Core / Lite)

- **Core (глубоко, с тестами):** identity, learning, tasks, analytics/«Прогресс», assistant \+ ML, notification, dashboard.  
- **Lite (минимально рабочий):** notes, community (polling раз в 4 с, без WebSocket), feed (без видео, опросов, репостов), calendar (view \+ CRUD событий).  
- **Stretch (только если есть запас):** портфолио, глобальный поиск, Фокус-режим. Иначе заглушка «Скоро».  
- Не добавляй фичи вне списка без запроса пользователя.

## Тестирование

- Домен (стратегии, State, подтипы): юнит-тесты без Spring.  
- Для иерархий: абстрактный контрактный тест, наследуемый тестом каждого подтипа (LSP).  
- Репозитории, аналитические запросы, триггеры, exclusion-констрейнт: интеграционные на Testcontainers (настоящая PostgreSQL, не H2).  
- API: `@SpringBootTest` \+ MockMvc на ключевые сценарии, включая права доступа по ролям.  
- ArchUnit: слои, `domain` без Spring, нет циклов между модулями, нет `@Data` в сущностях.  
- Цель: JaCoCo ≥ 70% по `domain` и `application`. Имена тестов: `should_<результат>_when_<условие>`.

## Как работать (workflow)

1. Начинай задачу с **плана** (plan mode): какие файлы, какие тесты, что затрагивает. Жди подтверждения для крупных изменений.  
2. Одна вертикальная задача за раз: миграция → сущность → репозиторий → сервис → контроллер → тест → экран.  
3. После зелёной проверки: небольшой коммит (`feat(tasks): ...`, `test(...)`, `fix(...)`). Не копи изменения.  
4. Перед «готово» запусти проверки и покажи вывод. Не говори «работает», если не запускал.  
5. Если требование неясно или нужен выбор между вариантами, спроси. Не выдумывай API библиотек: проверь в документации или в коде проекта.

## Definition of Done

- Код соответствует слоям и правилам выше, ArchUnit зелёный.  
- Есть тесты (юнит и интеграционный, где задета БД); `./mvnw verify` и фронтовые проверки зелёные.  
- Эндпоинт описан в OpenAPI, TS-клиент перегенерирован.  
- Экран соответствует макету и имеет состояния загрузки, пусто и ошибка.  
- Обновлён чек-лист статуса ниже.

## Нельзя

- Редактировать применённые Flyway-миграции, менять `ddl-auto`, добавлять H2.  
- Класть бизнес-логику в контроллеры или SQL в `domain`.  
- Менять `.github/workflows` и Dockerfile без явного запроса.  
- Хранить секреты в репозитории (только переменные окружения; `.env.example` обязателен).  
- Добавлять новые зависимости без объяснения зачем.  
- Коммитить в `main` напрямую: ветка на задачу, PR, зелёный CI.

## Глоссарий

Студент (Student), Преподаватель (Teacher), Куратор (Curator), Группа (StudyGroup, напр. D-23-2), Предмет (Subject), Занятие (Lesson: лекция/практика/лаба/экзамен), Курс группы (CourseOffering), Задача (Task: личная/от преподавателя/групповая), Назначение (TaskAssignment), Помощник Флоу (assistant), Лента (feed), Сообщество (community, чаты).

## Статус (обновляй)

- [ ] Нед.1: скелет, V1 схема, auth, деплой заглушки/логина, CI  
- [ ] Нед.2: learning, tasks, notifications, dashboard, notes, ONNX-спайк  
- [ ] Нед.3: analytics, ML \+ Флоу, chat, feed, calendar; **день 21: заморозка фич**  
- [ ] Нед.4: QA, прод-деплой, питч, речь, репетиции