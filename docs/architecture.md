# FLOW: архитектура бэкенда

Документ описывает бэкенд FLOW (`backend/`, пакет `app.flow`) по реальному коду: модули, слои, правила ArchUnit,
ООП-иерархии, паттерны проектирования, ML-пайплайн, безопасность и DevOps. Схема БД описана отдельно в
[db.md](db.md).

**Стек:** Java 21, Spring Boot 4.2.0, Spring Web / Data JPA / Security (`oauth2-resource-server`, JWT HS256),
Flyway, springdoc-openapi, `JdbcClient` для аналитики, PostgreSQL 16, ONNX Runtime 1.29.0 для инференса,
JUnit 5 + Testcontainers + ArchUnit 1.5.1 + JaCoCo для тестов.

---

## 1. Модульный монолит

### 1.1. Модули

Одно приложение (один JAR, один процесс, одна БД), разрезанное на модули по фичам (**package-by-feature**).
Каждый модуль лежит в `app.flow.<module>` и имеет одинаковую внутреннюю структуру слоёв.

| Модуль | Скоуп | Ответственность | Ключевые классы |
| --- | --- | --- | --- |
| `identity` | Core | Пользователи, роли, вход, JWT | `User` и подтипы, `UserFactory`, `AuthService`, `JwtTokenIssuer` |
| `learning` | Core | Группы, предметы, аудитории, курсы, расписание, материалы, оплаты | `Lesson` и подтипы, `LessonFactory`, `ScheduleService`, `PaymentService` |
| `tasks` | Core | Задачи, назначения, статусы, сдача работы со ссылкой, оценивание, GPA | `Task` и подтипы, `TaskStatus`, `TaskFactory`, `Submission`, `GradingStrategy`, `GpaScale` |
| `analytics` | Core | Экран «Прогресс» (только чтение, нативный SQL) | `ProgressService`, `JdbcProgressQueries` |
| `assistant` | Core | «Помощник Флоу»: риск срыва дедлайна (ML) с причинами, план занятий, «Радар рисков» для куратора и администратора | `RiskService`, `FallbackRiskScorer`, `OnnxRiskScorer`, `RiskReasonExplainer`, `RiskRadarService`, `AssistantAction` |
| `notification` | Core | Уведомления («колокольчик») | `NotificationListener`, `NotificationFactory` |
| `dashboard` | Core | Главный экран одним запросом | `DashboardFacade` |
| `calendar` | Lite | События и общая лента времени | `CalendarService`, `JdbcCalendarQueries` |
| `notes` | Lite | Личные заметки с поиском | `NoteService`, `JdbcNoteSearch` |
| `community` | Lite | Чаты группы и личные чаты (polling) | `CommunityService`, `ChatFactory` |
| `feed` | Lite | Лента постов, лайки, подписки | `FeedService`, `AuthorRecommendationStrategy` |
| `shared` | основа | Порт событий, ошибки, пагинация, `GlobalExceptionHandler` | `DomainEventPublisher`, `GlobalExceptionHandler` |
| `config` | основа | Security, OpenAPI, SPA fallback, `Clock` | `SecurityConfig`, `SpaFallbackFilter`, `TimeConfig` |
| `demo` | профиль `demo` | Демо-данные группы D-23-2 | `DemoDataRunner`, `DemoDataSeeder` |

### 1.2. Граф зависимостей между модулями

Граф построен по реальным `import` между пакетами `app.flow.*`. Сплошная стрелка означает вызов публичного
сервиса из слоя `application` (или использование доменного значения: `record`/`enum`). Пунктирная стрелка
означает подписку на доменные события. От `shared` зависят все модули; эти стрелки не показаны, чтобы не загромождать
схему.

```mermaid
flowchart TD
    dashboard[dashboard<br/>Facade]
    demo[demo<br/>profile demo]
    assistant[assistant<br/>Risk ML + Plan]
    notification[notification]
    analytics[analytics]
    calendar[calendar]
    community[community]
    notes[notes]
    feed[feed]
    tasks[tasks]
    learning[learning]
    identity[identity]
    config[config]
    shared[(shared)]

    dashboard --> analytics
    dashboard --> assistant
    dashboard --> calendar
    dashboard --> community
    dashboard --> notification
    dashboard --> tasks
    dashboard --> learning
    dashboard --> identity

    demo --> calendar
    demo --> feed
    demo --> notes
    demo --> tasks
    demo --> learning
    demo --> identity

    notification --> tasks
    notification -.->|RiskBecameHigh| assistant
    notification -.->|TaskCreated, AssignmentStatusChanged, AssignmentGraded| tasks
    notification -.->|DirectMessageSent| community
    notification -.->|PostCommented| feed
    notification --> identity

    assistant -.->|TaskCreated, AssignmentStatusChanged| tasks
    assistant --> learning
    assistant --> identity

    analytics --> identity
    calendar --> learning
    calendar --> identity
    community --> learning
    community --> identity
    notes --> learning
    notes --> identity
    feed --> identity
    tasks --> learning
    tasks --> identity
    learning --> identity
    identity --> config

    identity --> shared
    learning --> shared
    tasks --> shared
```

Что важно показать на защите:

- **Граф ацикличен** (это проверяет ArchUnit, см. 1.4). Нижний уровень: `shared` и `config`, затем `identity`, затем
  `learning`, затем `tasks`, наверху агрегаторы `dashboard` и `demo`.
- **Инверсия зависимостей между модулями.** `identity` нужно знать, существует ли группа, но `identity` не может
  зависеть от `learning` (иначе цикл `learning → identity → learning`). Поэтому `identity` объявляет свой порт
  `identity/application/StudyGroupDirectory.java`, а реализует его `learning/infra/StudyGroupDirectoryAdapter.java`.
  Правило `identity_does_not_depend_on_learning` в `ModuleBoundariesIT` закрепляет это.
- **`assistant → learning`.** `RiskRadarService` берёт посещаемость и долг по оплате только через публичные
  `learning/application/StudentStandingService` и `CourseQueryService`, а не через чужие репозитории. Обратной
  зависимости `learning → assistant` нет, поэтому цикла не возникает.
- **Шлюзы.** `tasks` обращается к чужим модулям через свои классы `tasks/application/LearningGateway.java` и
  `PeopleGateway.java`, а не напрямую из каждого сервиса.
- **События вместо прямых вызовов.** `tasks` ничего не знает об уведомлениях и ML: он публикует события, а
  `notification` и `assistant` на них подписываются (Observer, раздел 2.7).

### 1.3. Слои внутри модуля

```mermaid
flowchart LR
    api["api<br/>controllers + record DTO"] --> application["application<br/>services, @Transactional, views"]
    application --> domain["domain<br/>entities, value objects, strategies, ports"]
    infra["infra<br/>JPA / JdbcClient / ONNX, port adapters"] --> domain
```

| Слой | Что лежит | Правила |
| --- | --- | --- |
| `api` | `@RestController`, DTO (только `record`), маппинг в/из view | Нет бизнес-логики; не обращается к `infra` |
| `application` | Сервисы-оркестраторы (`@Service`, `@Transactional`), view-записи, команды, слушатели событий | Не знает про HTTP (`api`) и про хранилище (`infra`): работает через порты `domain` |
| `domain` | Сущности с поведением, `enum`/`record` value-объекты, стратегии, интерфейсы-порты (`TaskRepository`, `RiskScorer`, `PaymentLedger`, `DomainEventPublisher`) | Чистая Java: импорты только `java.*`, `jakarta.persistence.*` и доменов `app.flow` |
| `infra` | Spring Data-репозитории, `JdbcClient`-запросы, `OnnxRiskScorer`, адаптеры портов | Реализует порты `domain`; не зависит от `api` |

Стрелка `domain ← infra` и есть **Dependency Inversion**: домен объявляет интерфейс (`RiskFeatureSource`), инфраструктура
его реализует (`JdbcRiskFeatureSource`), и домен не зависит от SQL. Пример из `learning`: порт
`learning/domain/PaymentLedger.java` и адаптер `learning/infra/JpaPaymentLedger.java` (баланс и advisory-лок на
нативном SQL).

### 1.4. Автоматические правила ArchUnit

Все три класса лежат в `backend/src/test/java/app/flow/architecture/`, анализируют весь пакет `app.flow` без тестов
и выполняются в `./mvnw verify` (суффикс `*IT`), то есть блокируют мерж в CI.

**`LayerRulesIT`**: направление зависимостей между слоями.

| Правило | Суть |
| --- | --- |
| `domain_depends_on_no_other_layer` | `..domain..` не зависит от `..api..`, `..application..`, `..infra..` |
| `application_does_not_depend_on_api_or_infra` | Сервисы работают через порты домена и не знают про HTTP |
| `api_does_not_depend_on_infra` | Контроллеры идут через сервисы, а не в репозитории |
| `infra_does_not_depend_on_api` | Адаптеры не знают про HTTP-DTO |

**`DomainPurityIT`**: чистота домена и правила JPA-сущностей.

| Правило | Суть |
| --- | --- |
| `domain_uses_only_java_and_jpa_annotations` | Домен зависит только от `java..`, `jakarta.persistence..`, `app.flow..domain..` (никакого Spring) |
| `entities_live_in_domain` | Все `@Entity` лежат в `domain` |
| `entities_are_not_lombok_data` | Нет `@Data` |
| `entities_have_no_public_setters` | Нет публичных `setX`: состояние меняют методы поведения с проверкой инвариантов |
| `entities_are_proxyable` | Сущность не `final` и имеет `protected` конструктор без аргументов (для Hibernate) |
| `entity_fields_are_not_final` | Hibernate пишет поля напрямую при загрузке |

**`ModuleBoundariesIT`**: границы модулей.

| Правило | Суть |
| --- | --- |
| `top_level_packages_are_free_of_cycles` | Нет циклов между срезами `app.flow.(*)..` |
| `shared_does_not_depend_on_feature_modules` | `shared` не знает ни одного фича-модуля |
| `identity_does_not_depend_on_learning` | Закрепляет инверсию через `StudyGroupDirectory` |
| `<module>_is_used_only_through_application` (×11) | Снаружи модуля разрешены только его `application`, `domain.event` и доменные `record`/`enum` (`Role`, `TaskStatus`, `RiskLevel`). Чужие `api`, `infra`, сущности и репозитории запрещены |

---

## 2. ООП: иерархии и паттерны проектирования

### 2.1. Сводная таблица

| Паттерн / принцип | Где в коде | Участники | Зачем |
| --- | --- | --- | --- |
| Наследование + полиморфизм (LSP) | `identity/domain/` | `abstract User` → `Student`, `Teacher`, `Curator`, `Admin` | Роль и принадлежность к группе отвечает сам подтип (`role()`, `studyGroupId()`), без `instanceof` |
| Наследование + Template Method | `learning/domain/` | `abstract Lesson` → `Lecture`, `Practice`, `LabWork`, `ExamLesson` | Общее правило слота в базовом классе, лимит длительности (`maxDuration()`) и оцениваемость в подтипе |
| Наследование + Template Method | `tasks/domain/` | `abstract Task` → `PersonalTask`; `abstract ReviewedTask` → `TeacherTask`, `GroupTask` | Проверка преподавателем, обязательность курса и дедлайна, минимум исполнителей в подтипе |
| State | `tasks/domain/TaskStatus.java` | `TODO`, `IN_PROGRESS`, `SUBMITTED`, `DONE`; `TaskAssignment` | Каждое состояние само решает, куда можно перейти. Матрица продублирована триггером БД |
| Strategy | `tasks/domain/grading/` | `GradingStrategy` → `SimpleGradingStrategy`, `WeightedGradingStrategy`, `BestNGradingStrategy`; выбор: `GradingMethod` | Способ итоговой оценки курса выбирается из БД (`course_grading_policies`) |
| Strategy | `assistant/domain/` | `PlanningStrategy` → `EarliestDeadlinePlanning`, `HighestRiskPlanning` (через `OrderedPlanningStrategy`) | Разные режимы плана занятий |
| Strategy | `tasks/domain/grading/GpaScale.java` | `FourPointGpaScale` (A=4 … F=0); бин в `tasks/application/GradingConfig` | Перевод итогового процента курса в баллы и средний GPA по шкале 4.0; другая шкала = новый класс |
| Strategy | `assistant/domain/RiskScorer.java` | `RuleBasedRiskScorer` (domain), `OnnxRiskScorer` (infra) | Оценка риска правилами или ML-моделью |
| Strategy + Template Method | `feed/domain/AuthorRecommendationStrategy.java` | `SameGroupAuthors`, `PopularAuthors` | Источник рекомендаций авторов; общие фильтры в `final recommend()` |
| Decorator | `assistant/application/FallbackRiskScorer.java` | Оборачивает `OnnxRiskScorer` и `RuleBasedRiskScorer` | Приложение не падает без модели или при ошибке инференса |
| Factory | `tasks/domain/TaskFactory.java`, `notification/domain/NotificationFactory.java`, `community/domain/ChatFactory.java` (+ `UserFactory`, `LessonFactory`) | `EnumMap<Kind, Function<Draft, T>>` или метод на каждый вид | Создание нужного подтипа без `switch` в сервисах |
| Observer | `shared/domain/DomainEventPublisher.java` + `@TransactionalEventListener(AFTER_COMMIT)` | Издатели: `TaskService`, `RiskService`; подписчики: `NotificationListener`, `RiskRecalculationListener` | Уведомления и пересчёт риска без связи модулей напрямую, только после коммита |
| Facade | `dashboard/application/DashboardFacade.java` | 8 сервисов других модулей | Главный экран одним вызовом |
| Command | `assistant/application/AssistantAction.java` | `MakePlanAction`, `ShowRisksAction`, `RecalculateRisksAction` | Новая способность помощника = новый класс, диспетчер не меняется |
| Value Object | `tasks/domain/Submission.java` | `record Submission(link, comment)` в `TaskAssignment` | Сдача на проверку: пустой текст = нет значения, ссылка только `http(s)` (то же правило `CHECK` в V23) |
| Rule chain (Explainer) | `assistant/domain/RiskReasonExplainer.java` | Упорядоченный список правил по 15 признакам `v_task_features` | До 3 понятных причин риска независимо от того, ответила ML-модель или правила |
| Ports & Adapters | `*/domain/*Repository`, `PaymentLedger`, `RiskFeatureSource`, `TokenIssuer`, `DomainEventPublisher` | Реализации в `*/infra` | Домен не зависит от Spring, JPA-репозиториев и SQL |

Принцип **Open/Closed** проходит через все паттерны: новая стратегия оценивания, новый вид задачи, новое действие
помощника или новый вид уведомления добавляются новым классом и одной регистрацией, без правки существующих `if/switch`.

### 2.2. Наследование и полиморфизм (LSP)

Все три иерархии хранятся в БД как `SINGLE_TABLE` (подробно в [db.md, раздел 2.2](db.md#22-иерархии-через-single_table--check)).
Базовые классы `abstract`, у каждого класса есть `protected` конструктор без аргументов «For Hibernate only»,
публичные конструкторы проверяют инварианты, публичных сеттеров нет.

**`User`** (`identity/domain/User.java`, дискриминатор `role`):

| Подтип | `@DiscriminatorValue` | Что отличается |
| --- | --- | --- |
| `Student` | `STUDENT` | Обязательный `groupId`; переопределяет `studyGroupId()`; метод `transferTo(groupId)` |
| `Teacher` | `TEACHER` | Обязательный `department`; `moveToDepartment()` |
| `Curator` | `CURATOR` | Необязательный `department` |
| `Admin` | `ADMIN` | Без собственных полей |

`User.studyGroupId()` по умолчанию возвращает `null`, и только `Student` его переопределяет. Поэтому вызывающему коду
не нужен `instanceof Student`.

**`Lesson`** (`learning/domain/Lesson.java`, дискриминатор `lesson_type`):

| Подтип | `type()` | `isGraded()` | `maxDuration()` |
| --- | --- | --- | --- |
| `Lecture` | `LECTURE` | `false` | 2 ч |
| `Practice` | `PRACTICE` | `false` | 2 ч |
| `LabWork` | `LAB_WORK` | `true` | 4 ч |
| `ExamLesson` | `EXAM` | `true` | 4 ч |

Template Method: приватный `requireValidSlot()` в базовом классе проверяет «конец после начала» и «не короче
30 минут» (`MIN_DURATION`), а верхний предел спрашивает у подтипа через `maxDuration()`.

**`Task`** (`tasks/domain/Task.java`, дискриминатор `kind`, корень агрегата с `List<TaskAssignment>`):

| Подтип | `requiresReview()` | `belongsToCourse()` | `minAssignees()` | Оценивание |
| --- | --- | --- | --- | --- |
| `PersonalTask` | `false` | `false` | 1 | нет |
| `TeacherTask` (через `ReviewedTask`) | `true` | `true` | 1 | `maxScore`, `weight`; может оценивать занятие (`lessonId`) |
| `GroupTask` (через `ReviewedTask`) | `true` | `true` | 2 (`MIN_TEAM_SIZE`) | `maxScore`, `weight` |

Template Method: `Task.requireValidDeadline()` и `Task.assignTo()` написаны один раз, а «нужен ли дедлайн» и
«сколько минимум студентов» решает подтип.

**Проверка LSP тестами.** Для каждой иерархии есть абстрактный контрактный тест, и тест каждого подтипа его
наследует, то есть каждый подтип обязан пройти общие проверки базового типа:

| Контракт | Наследники |
| --- | --- |
| `identity/domain/UserContractTest<T extends User>` | `StudentTest`, `TeacherTest`, `CuratorTest`, `AdminTest` |
| `learning/domain/LessonContractTest<T extends Lesson>` | `LectureTest`, `PracticeTest`, `LabWorkTest`, `ExamLessonTest` |
| `tasks/domain/TaskContractTest<T extends Task>` | `PersonalTaskTest`, `TeacherTaskTest`, `GroupTaskTest` |
| `tasks/domain/grading/GradingStrategyContractTest` | `SimpleGradingStrategyTest`, `WeightedGradingStrategyTest`, `BestNGradingStrategyTest` |
| `assistant/domain/PlanningStrategyContractTest` | `EarliestDeadlinePlanningTest`, `HighestRiskPlanningTest` |

### 2.3. State: `TaskStatus`

`tasks/domain/TaskStatus.java` — `enum` с телом у каждой константы (constant-specific methods). Каждое состояние само
реализует `canTransitionTo(target, reviewRequired)` и `next(reviewRequired)`; общий `transitionTo()` бросает
`IllegalStatusTransitionException` при запрещённом переходе.

```mermaid
stateDiagram-v2
    [*] --> TODO
    TODO --> IN_PROGRESS : take
    IN_PROGRESS --> SUBMITTED : submit, review required
    IN_PROGRESS --> DONE : finish, personal task
    SUBMITTED --> DONE : accept
    SUBMITTED --> IN_PROGRESS : send back
    DONE --> [*]
```

- `reviewRequired` приходит из подтипа задачи (`Task.requiresReview()`): у `PersonalTask` нет шага «На проверке».
- Действия людей описаны в `TaskAssignment`: `advanceByStudent()` (студент не может сам принять свою работу),
  `accept()`, `sendBack()`, `grade(score)` (только для `DONE`).
- **Матрица продублирована в БД** (V5: `task_status_transition_allowed`, триггер
  `trg_task_assignments_check_status`, история в `task_status_history`). Тест `tasks/infra/TaskStatusTransitionIT`
  перебирает все пары статусов для каждого вида задачи и сверяет решение Java и триггера. Менять матрицу можно только
  синхронно: enum + новая миграция + тест в одном PR.

### 2.4. Strategy

| Интерфейс | Реализации | Как выбирается |
| --- | --- | --- |
| `tasks/domain/grading/GradingStrategy` — `Optional<BigDecimal> finalPercent(List<GradedWork>)` | `SimpleGradingStrategy`, `WeightedGradingStrategy`, `BestNGradingStrategy` (общий предок `RatioGradingStrategy`) | `GradingMethod` (`SIMPLE`, `WEIGHTED`, `BEST_N`): каждая константа сама строит свою стратегию в `strategy(bestN)`, без `switch`. Метод курса хранится в `course_grading_policies`, по умолчанию `WEIGHTED` |
| `assistant/domain/PlanningStrategy` — `StudyPlan plan(...)` | `EarliestDeadlinePlanning`, `HighestRiskPlanning` (общий предок `OrderedPlanningStrategy`) | Бины в `AssistantConfig`; `PlanningService` получает `List<PlanningStrategy>` и выбирает по `PlanningMode` |
| `assistant/domain/RiskScorer` — `RiskScore score(RiskFeatures)`, `isAvailable()` | `RuleBasedRiskScorer` (объяснимые правила + сигмоида), `OnnxRiskScorer` (ML-модель) | Комбинирует декоратор `FallbackRiskScorer` (2.5) |
| `tasks/domain/grading/GpaScale` — баллы за процент курса и средний GPA | `FourPointGpaScale` | Бин в `GradingConfig`; другой колледж подключает свою шкалу там же |
| `feed/domain/AuthorRecommendationStrategy` (абстрактный класс) | `SameGroupAuthors`, `PopularAuthors` | Бины в `FeedConfig`; `FeedService` получает `List<AuthorRecommendationStrategy>` и выбирает по `RecommendationMode`. Общие правила (не себя, не тех, на кого уже подписан, сортировка, лимит) в `final recommend()` (Template Method) |

Похожая конструкция есть и в расписании: `learning/application/schedule/ScheduleScopePolicy` с реализациями
`StudentSchedulePolicy`, `TeacherSchedulePolicy`, `CuratorSchedulePolicy`, `AdminSchedulePolicy` определяет, чьё
расписание видит пользователь каждой роли.

### 2.5. Decorator: `FallbackRiskScorer`

```java
// assistant/application/FallbackRiskScorer.java
public RiskScore score(RiskFeatures features) {
    if (!primary.isAvailable()) {
        return fallback.score(features);
    }
    try {
        return primary.score(features);
    } catch (RuntimeException ex) {
        log.warn("Primary risk scorer failed ...", ex);
        return fallback.score(features);
    }
}
```

- `FallbackRiskScorer` сам реализует `RiskScorer`, поэтому для клиента (`RiskService`) он неотличим от обычной
  стратегии. Это и делает его декоратором, а не просто `if`.
- Сборка в `assistant/infra/RiskScorerConfig.java`: бин `OnnxRiskScorer` загружается из
  `classpath:models/risk.onnx`, а бин `@Primary RiskScorer` = `new FallbackRiskScorer(onnx, new RuleBasedRiskScorer())`.
- `OnnxRiskScorer.load()` никогда не бросает исключение: без файла модели, с моделью не того размера (число признаков
  ≠ 15) или когда нативная библиотека не грузится (`LinkageError`), он возвращает «недоступный» экземпляр.
- В `task_risk_scores.scorer` сохраняется, кто ответил: `ONNX` или `RULE_BASED`.
- Почему риск высокий, объясняет отдельный `assistant/domain/RiskReasonExplainer`: он читает те же 15 признаков и
  возвращает до трёх причин («До дедлайна менее 24 ч», «Посещаемость 60% за 30 дней»), поэтому объяснение не зависит
  от того, кто посчитал вероятность. `RiskRadarService` собирает «Радар рисков»: ML-риск, посещаемость и долг по каждому
  студенту видимых групп (куратор видит только свои группы, администратор любую).

### 2.6. Factory

| Фабрика | Как устроена | Что гарантирует |
| --- | --- | --- |
| `tasks/domain/TaskFactory` | `EnumMap<TaskKind, Function<TaskDraft, Task>>` | Нужный подтип по `kind`; поля, недопустимые для вида задачи (например, `lessonId` у личной), отклоняются, а не молча теряются |
| `notification/domain/NotificationFactory` | Метод на каждый вид: `newTask`, `workSubmitted`, `workAccepted`, `workReturned`, `highRisk`, `taskGraded`, `deadlineSoon`, `newMessage`, `newComment` | Тип и текст уведомления всегда соответствуют друг другу |
| `community/domain/ChatFactory` | `groupChat(groupId)`, `directChat(a, b)` | Личный чат упорядочивает пару (`min`, `max`), запрещает чат с самим собой |
| `identity/domain/UserFactory`, `learning/domain/LessonFactory` | `EnumMap` по `Role` / `LessonType` | Новый подтип = новый класс + одна строка регистрации |

### 2.7. Observer: доменные события

```mermaid
sequenceDiagram
    participant C as TaskController
    participant S as TaskService
    participant P as DomainEventPublisher
    participant DB as PostgreSQL
    participant R as RiskRecalculationListener
    participant N as NotificationListener

    C->>S: advance status
    S->>DB: saveAndFlush (trigger checks and writes history)
    S->>P: publish(AssignmentStatusChanged)
    S->>DB: COMMIT
    Note over P,N: AFTER_COMMIT: listeners run only if the commit succeeded
    P-->>R: on(AssignmentStatusChanged)
    R->>DB: REQUIRES_NEW, recalculate risk, save task_risk_scores
    P-->>N: on(AssignmentStatusChanged)
    N->>DB: REQUIRES_NEW, insert notification
```

- **Порт и адаптер:** `shared/domain/DomainEventPublisher` (интерфейс без Spring) и
  `shared/infra/SpringDomainEventPublisher` (передаёт событие в `ApplicationEventPublisher`).
- **События** (неизменяемые `record`, реализуют `DomainEvent`): `tasks/domain/event/TaskCreated`,
  `tasks/domain/event/AssignmentStatusChanged`, `tasks/domain/event/AssignmentGraded`,
  `assistant/domain/event/RiskBecameHigh`, `community/domain/event/DirectMessageSent`,
  `feed/domain/event/PostCommented`.
- **Издатели:** `TaskService` (создание задачи, смена статуса, новая оценка), `RiskService` (риск стал `HIGH`, а
  раньше не был), `CommunityService` (сообщение в личном чате), `CommentService` (комментарий к посту).
- **Подписчики:**
  - `notification/application/NotificationListener`: шесть методов `@TransactionalEventListener(phase = AFTER_COMMIT)`
    + `@Transactional(REQUIRES_NEW)`;
  - `assistant/application/RiskRecalculationListener`: `AFTER_COMMIT`, отдельная транзакция `REQUIRES_NEW` на
    каждого студента через `TransactionTemplate`.
- **Почему `AFTER_COMMIT`:** никто не получит уведомление о задаче, создание которой откатилось. **Почему
  `REQUIRES_NEW`:** после коммита исходная транзакция уже завершена, для записи нужна новая. Ошибка подписчика
  логируется и не превращается в ошибку для пользователя, чьё действие уже сохранено.
- Цепочка событий: смена статуса → пересчёт риска → `RiskBecameHigh` → уведомление «Высокий риск не успеть».
- **По расписанию** (`config/SchedulingConfig` + `@Scheduled`, выключается `flow.scheduling.enabled=false`):
  `assistant/application/RiskRefreshJob` раз в 4 часа пересчитывает студентов с устаревшей или отсутствующей
  оценкой риска; `notification/application/DeadlineReminderJob` раз в час создаёт «Скоро дедлайн» для работ со
  сроком в ближайшие 24 часа. Идемпотентность напоминаний гарантирует БД (частичный уникальный индекс, V19).
- Тесты: `NotificationFlowIT`, `NotificationTriggersIT`, `RiskRecalculationIT`.

### 2.8. Facade: `DashboardFacade`

`dashboard/application/DashboardFacade.java` собирает главный экран одним вызовом `dashboard(userId)` из восьми
публичных сервисов: `UserQueryService`, `ScheduleService`, `TaskQueryService`, `CommunityService`, `CalendarService`,
`NotificationService`, `ProgressService`, `AssistantService`. Фасад не хранит данных и не содержит бизнес-правил.
Какие блоки видит роль, задано таблицей, а не цепочкой `if`:

```java
private static final Map<Role, Set<DashboardSection>> SECTIONS = new EnumMap<>(Map.of(
        Role.STUDENT, EnumSet.of(SCHEDULE, MY_TASKS, CHATS, UPCOMING, PROGRESS, RISKS),
        Role.TEACHER, EnumSet.of(SCHEDULE, AUTHORED_TASKS, CHATS, UPCOMING),
        Role.CURATOR, EnumSet.of(SCHEDULE, CHATS, UPCOMING),
        Role.ADMIN,   EnumSet.of(UPCOMING)));
```

Тест: `DashboardApiIT`.

### 2.9. Command: `AssistantAction`

```java
// assistant/application/AssistantAction.java
public interface AssistantAction {
    String id();            // key in the URL, e.g. "make-plan"
    String title();         // button text
    String description();
    AssistantReply execute(AssistantRequest request);
}
```

- Реализации в `assistant/application/action/`: `MakePlanAction` (`make-plan`), `ShowRisksAction` (`show-risks`),
  `RecalculateRisksAction` (`recalculate-risks`).
- `AssistantService` получает `List<AssistantAction>` от Spring, складывает в `Map` по `id()` и падает при старте,
  если два действия имеют одинаковый `id`.
- HTTP: `GET /api/assistant/actions` (меню кнопок), `POST /api/assistant/actions/{actionId}` (выполнить команду).
- Новая способность помощника добавляется одним новым классом-бином; диспетчер и контроллер не меняются.
- Тест: `AssistantApiIT`.

---

## 3. Сквозной пайплайн Data Analytics и ML

### 3.1. Схема

```mermaid
flowchart TB
    subgraph PG["PostgreSQL 16"]
        T1[(tasks)]
        T2[(task_assignments)]
        T3[(task_status_history<br/>written by trigger)]
        V[v_task_features<br/>15 features + label]
        RS[(task_risk_scores)]
        T1 --> V
        T2 --> V
        T3 --> V
    end

    subgraph PY["ml/ - Python, offline"]
        FJ[features.json<br/>15 names, fixed order]
        GEN[generate.py<br/>synthetic, 25000 rows, seed 42]
        CSV[data/synthetic_tasks.csv]
        TR[train.py<br/>LogReg vs RandomForest vs GradBoosting]
        MET[reports/metrics.json<br/>feature_importance.json]
        GOLD[golden/golden.json<br/>20 cases]
        FJ --> GEN --> CSV --> TR
        TR --> MET
        TR --> GOLD
    end

    ONNX[[risk.onnx<br/>zipmap=False]]
    TR -->|skl2onnx| ONNX

    subgraph JAVA["Spring Boot - assistant module"]
        SRC[JdbcRiskFeatureSource]
        RF[RiskFeatures.NAMES]
        FB[FallbackRiskScorer]
        OX[OnnxRiskScorer]
        RB[RuleBasedRiskScorer]
        SVC[RiskService]
        SRC --> RF --> SVC --> FB
        FB --> OX
        FB -.->|fallback| RB
    end

    V --> SRC
    ONNX --> OX
    SVC --> RS
    GOLD --> GT{{OnnxRiskScorerGoldenTest<br/>eps 1e-4}}
    ONNX --> GT
```

### 3.2. Шаги пайплайна

1. **Данные в PostgreSQL.** Задачи, назначения и история статусов (её пишет только триггер V5, поэтому она полна).
2. **`v_task_features` (V7, v2 с V22)** превращает их в строку на каждое назначение: 15 признаков
   (`days_given`, `hours_left`, `status_rank`, `hours_in_status`, `is_group`, `is_graded`, `weight`,
   `parallel_load`, `past_late_ratio`, `past_score_ratio`, `attendance_rate_30d`, `recent_absent_count`,
   `rework_count`, `lessons_until_deadline`, `course_past_score_ratio`) и метку `missed_deadline`. Исторические
   признаки смотрят только до среза `least(b.deadline, now())`, чтобы не было утечки будущего. Подробно в
   [db.md, раздел 3.4](db.md#34-представления-и-нативная-аналитика).
3. **Контракт признаков** зафиксирован в трёх местах, и все три проверяются:
   - `ml/features.json`: `train.py` сверяет с ним колонки CSV, ширина входа ONNX берётся из его длины;
   - `assistant/domain/RiskFeatures.NAMES`: `JdbcRiskFeatureSource` строит `SELECT` из этого списка;
   - колонки `v_task_features`: тест `RiskFeaturesContractIT` сверяет имена, порядок и тип `double precision`.
4. **`ml/generate.py`**: синтетический датасет. 25 000 строк, `RANDOM_SEED = 42`, пять профилей студентов
   (`disciplined` 25%, `average` 30%, `procrastinator` 20%, `overloaded` 15%, `newcomer` 10%). Метка сэмплируется
   из логистической функции от признаков с шумом. Базовые распределения (`past_late_ratio`, `past_score_ratio`,
   `weight`, доля просрочек, связь вовлечённости с просрочкой) откалиброваны по реальному датасету OULAD
   (CC BY 4.0). У новичков значения по умолчанию, как `coalesce` в представлении. Доля просрочек: 31,78%
   (OULAD: 32,5%).
5. **`ml/train.py`**: стратифицированное деление 80/20 (20 000 / 5 000), 5-кратная стратифицированная кросс-валидация,
   три кандидата в `sklearn.Pipeline`, победитель по `test.roc_auc` (при разнице меньше 0.002 выбирается меньший
   Brier score).
6. **Экспорт в ONNX**: `skl2onnx` с `options = {id(clf): {"zipmap": False}}`, поэтому вероятности приходят тензором
   `float32 [n, 2]`, а не списком словарей. Вход `float_input [None, 15]`, выход переименован в
   `output_probability` (это имя ждёт `application.yml`: `flow.risk.probability-output`). Файл:
   `backend/src/main/resources/models/risk.onnx`. Сам `train.py` проверяет паритет scikit-learn и onnxruntime
   с допуском `1e-5` (батчем и по одной строке, как в Java).
7. **Golden-файл** `ml/golden/golden.json`: 20 случаев (12 вручную подобранных граничных сценариев + 8 строк по
   квантилям вероятности из теста) с эталонной вероятностью из Python.
8. **Инференс в Java**: `RiskRecalculationListener` (после коммита) → `RiskService.recalculateForStudent` →
   `JdbcRiskFeatureSource` читает `v_task_features` → `FallbackRiskScorer` → `OnnxRiskScorer` (или правила) →
   `RiskLevel.of(p)`: `LOW < 0.35 ≤ MEDIUM < 0.65 ≤ HIGH` → upsert в `task_risk_scores` → при переходе в `HIGH`
   событие `RiskBecameHigh` → уведомление.
9. **Golden-тест** `assistant/infra/OnnxRiskScorerGoldenTest` загружает `risk.onnx`, прогоняет все строки
   `golden.json` через `OnnxRiskScorer` и требует совпадения с Python с точностью `1e-4`. Это быстрый `*Test`
   (без Docker): если модели или golden-файла нет, он помечается как skipped, а не passed.

Python в продакшене не используется: Java загружает готовый `.onnx` через ONNX Runtime.

### 3.3. Сравнение моделей (`ml/reports/metrics.json`)

| Модель | CV ROC-AUC (5 фолдов) | Test ROC-AUC | F1 | Precision | Recall | Brier |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `LogisticRegression` (+ `StandardScaler`) | 0.9449 ± 0.0016 | 0.9434 | 0.8176 | 0.8592 | 0.7797 | 0.0832 |
| `RandomForestClassifier` (200 деревьев, глубина 10) | 0.9576 ± 0.0013 | 0.9572 | 0.8339 | 0.8832 | 0.7898 | 0.0749 |
| **`GradientBoostingClassifier`** (150 деревьев, lr 0.05) | **0.9613 ± 0.0012** | **0.9591** | **0.8400** | 0.8790 | **0.8043** | **0.0711** |

Победитель: `GradientBoostingClassifier`. Расхождение ONNX и scikit-learn: `1.08e-07` (батч), `8.15e-08` (по строке).
Самые важные признаки (`ml/reports/feature_importance.json`): `hours_left` (0.53), `past_late_ratio` (0.25),
`status_rank` (0.15), `attendance_rate_30d` (0.03).

**Обоснование размера выборки (кривая обучения, общий тест 10 000 строк, `seed = 9999`):**

| `n_train` | EPV (`ev/15`) | Train AUC | Test AUC | Gap (`Tr−Te`) | Test Brier | Brier (`rework≥1 OR absent≥2`) |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 2 000 | 44.2 | 0.9802 | 0.9548 | 0.0254 | 0.0730 | 0.0849 |
| 4 800 | 100.0 | 0.9746 | 0.9598 | 0.0148 | 0.0685 | 0.0789 |
| **20 000** | **433.1** | **0.9661** | **0.9613** | **0.0048** | **0.0666** | **0.0759** |
| 30 000 | 646.8 | 0.9668 | 0.9619 | 0.0049 | 0.0660 | 0.0755 |

К `20 000` в train (`25 000` всего при сплите 80/20) разрыв переобучения `Train − Test AUC` падает в 3 раза
(`0.0148 → 0.0048`) и выходит на плато, а Brier на редком срезе снижается на `0.0030`.

**Проверка на реальных данных** (`ml/benchmark_oulad.py`, `ml/reports/oulad_benchmark.json`): те же модели на
реальном OULAD (обучение на семестрах до 2014J, тест на 2014J, 60 107 строк) по пересекающимся признакам дают
ROC-AUC 0.86 (6 строгих аналогов) и 0.91 (плюс прокси вовлечённости по активности в VLE); Brier 0.14 / 0.11 против
0.25 у константы.

### 3.4. Честные оговорки (сказать комиссии самим)

- **Данные синтетические** (`"synthetic": true` в `metrics.json`, указано в `ml/README.md`). Реальные данные студентов
  не использовались. Метрики доказывают, что пайплайн работает от начала до конца, но не качество на реальном
  колледже.
- `train.py` читает CSV из `generate.py`, а не саму `v_task_features`. Генератор повторяет контракт представления
  (те же 15 колонок в том же порядке, те же значения по умолчанию), и это проверяется кодом. При появлении реальных
  данных выгрузка из представления заменит CSV без изменений в Java.
- Высокий ROC-AUC отчасти объясняется устройством генератора: для завершённых работ метка почти однозначно
  определяется знаком `hours_left`. Поэтому `hours_left` и доминирует в важности признаков.
- Без модели система работает: `RuleBasedRiskScorer` даёт объяснимую оценку, и это видно в колонке `scorer`.

---

## 4. Безопасность и DevOps

### 4.1. Аутентификация: JWT без внешнего провайдера

`config/SecurityConfig.java`:

- **Stateless:** `SessionCreationPolicy.STATELESS`, CSRF отключён (токен в заголовке, cookie не используются).
- **Токены HS256:** `NimbusJwtEncoder`/`NimbusJwtDecoder` с секретным ключом; декодер проверяет срок действия и
  `iss` (`JwtValidators.createDefaultWithIssuer`). Токены выпускает `identity/infra/JwtTokenIssuer` (реализация
  доменного порта `TokenIssuer`).
- **Роли:** claim `role` превращается в authority `ROLE_<role>` (`JwtGrantedAuthoritiesConverter`).
- **Правила доступа:** `POST /api/auth/login` и Swagger открыты; `GET /actuator/health` открыт, остальной
  `/actuator/**` закрыт (`denyAll`); `/api/admin/**` только `ADMIN`; остальной `/api/**` требует токен; всё прочее
  (статика SPA) открыто. Более тонкие правила (чужая группа, чужая задача) проверяют сервисы и бросают
  `ForbiddenException`.
- **Пароли:** `BCryptPasswordEncoder`.
- **Секрет** (`config/JwtProperties.java`): берётся из `JWT_SECRET`, не короче 32 байт, приложение не стартует,
  если значение начинается с `change-me` (плейсхолдер из `.env*.example`). Время жизни токена 8 ч,
  с «Запомнить меня» 14 дней.
- **Первый администратор** создаётся `identity/infra/AdminBootstrapRunner` из `FLOW_ADMIN_EMAIL`/`FLOW_ADMIN_PASSWORD`,
  пока таблица `users` пуста.

### 4.2. Ошибки в формате RFC 7807 (`ProblemDetail`)

Единый `shared/api/GlobalExceptionHandler.java` (`@RestControllerAdvice`, наследует
`ResponseEntityExceptionHandler`) отдаёт `application/problem+json`:

| Исключение | HTTP | `title` |
| --- | --- | --- |
| `AuthenticationFailedException`, `AuthenticationException` | 401 | «Не удалось войти» / «Требуется вход» |
| `AccessDeniedException`, `ForbiddenException` | 403 | «Доступ запрещён» |
| `NotFoundException` | 404 | «Не найдено» |
| `ConflictException`, `DataIntegrityViolationException` (нарушено ограничение БД) | 409 | «Конфликт» |
| `IllegalArgumentException` (нарушен инвариант домена) | 400 | «Некорректные данные» |
| `MethodArgumentNotValidException` (Bean Validation) | 400 | «Ошибка валидации» + `errors: {field: message}` |
| любое другое | 500 | «Внутренняя ошибка» (детали только в логе) |

Ошибки 401/403 из цепочки фильтров Spring Security (до контроллеров) оформляет
`config/ProblemDetailsSecurityHandler.java` в том же формате.

### 4.3. Один контейнер, один URL

- Все эндпоинты под `/api`. CORS не включается: фронтенд и API отдаются с одного домена.
- `config/SpaFallbackFilter.java`: любой `GET` без точки в пути, кроме `/api`, `/v3/api-docs`, `/swagger-ui`,
  `/error`, `/actuator`, пересылается на `/index.html`. Поэтому прямой заход на `/tasks` и обновление страницы
  работают. Это фильтр, а не контроллер на `/**`, чтобы не перехватывать статику. Тест: `SpaFallbackIT`.
- `/actuator/health` открыт только для статуса (`show-details: never`), остальные эндпоинты Actuator выключены.

### 4.4. Dockerfile (multi-stage)

| Стадия | Образ | Что делает |
| --- | --- | --- |
| 1. `frontend` | `node:22-alpine` | `npm ci && npm run build`. **Пока закомментирована** (TODO до мержа `frontend/`, см. [deploy.md](deploy.md)) |
| 2. `backend` | `eclipse-temurin:21.0.13_9-jdk-noble@sha256:…` | Сначала `dependency:go-offline` (кэш слоя зависимостей), затем `package -DskipTests` (тесты гоняет CI) |
| 3. runtime | `eclipse-temurin:21.0.13_9-jre-noble@sha256:…` | Только JRE и `app.jar` |

- **Образ на glibc (Ubuntu Noble), а не Alpine:** нативная библиотека ONNX Runtime не загружается на `musl`.
- **Базовые образы закреплены по версии и digest:** одна и та же сборка всегда на одной и той же ОС и JDK.
- **Non-root:** создаются системные группа и пользователь `flow`, файлы принадлежат ему, `USER flow`.
- **`HEALTHCHECK`:** `curl -fsS http://localhost:8080/actuator/health` каждые 30 с.
- **JVM в контейнере:** `-XX:MaxRAMPercentage=75.0`.
- Конфигурация только через переменные окружения (`SPRING_DATASOURCE_*`, `JWT_SECRET`, `FLOW_ADMIN_*`); секретов в
  образе нет.

### 4.5. Профиль `demo`

- `demo/DemoDataRunner` (`@Profile("demo")`, `ApplicationRunner`) при старте вызывает `DemoDataSeeder.seed()`:
  демо-группа D-23-2 с синтетическими пользователями, расписанием, задачами, заметками, постами и событиями.
- Ошибка заполнения логируется и **не останавливает** приложение: демо-данные необязательны.
- Пароль демо-пользователей задаётся `FLOW_DEMO_PASSWORD` (`application-demo.yml`). Запуск:
  `--spring.profiles.active=local,demo`. Тест: `DemoSeedIT`.

### 4.6. Тесты и CI

Соглашение: `*Test` (Surefire, `./mvnw test`) — быстрые юнит-тесты без Docker и Spring-контекста; `*IT` (Failsafe,
`./mvnw verify`) — интеграционные тесты на настоящей PostgreSQL через Testcontainers, MockMvc и ArchUnit. H2 не
используется.

`.github/workflows/ci.yml` (на каждый PR и push в `main`):

| Джоба | Шаги |
| --- | --- |
| `backend` («Backend verify») | JDK 21 Temurin + кэш Maven → загрузка Maven с 3 повторами → `./mvnw verify`: юнит-тесты, `*IT` на Testcontainers, ArchUnit, Spotless (`palantirJavaFormat`), JaCoCo. При падении отчёты Surefire/Failsafe загружаются как артефакт |
| `docker-build` (`needs: backend`) | Buildx с кэшем GitHub Actions → сборка образа из `Dockerfile` без публикации → **Trivy**: падение на `CRITICAL` уязвимостях, для которых есть исправление (`ignore-unfixed`) |
| `frontend` | Подготовлена и закомментирована до мержа `frontend/` |

- **JaCoCo:** правило на `app/flow/*/domain/**` и `app/flow/*/application/**`, счётчик `LINE`, порог из свойства
  `jacoco.minimum` в `pom.xml`. Сейчас там `0.70`, порог обязателен.
- **Защита цепочки поставки:** сторонние actions закреплены полным SHA коммита (тег в комментарии), `permissions:
  contents: read`, `concurrency` отменяет устаревшие прогоны.
- Ключевые интеграционные тесты: `TaskStatusTransitionIT` (Java ↔ триггер), `RiskFeaturesContractIT` (Java ↔
  представление), `ProgressQueriesIT` и `AnalyticsViewsIT` (аналитика на известных данных), `PaymentTransactionIT`
  (advisory-лок), `ChatCreationConcurrencyIT` (`ON CONFLICT`), `LearningSchemaIT` (`EXCLUDE`), `*ApiIT` (права по
  ролям через MockMvc), `LayerRulesIT`, `DomainPurityIT`, `ModuleBoundariesIT`.
