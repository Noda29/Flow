# FLOW: база данных

Документ описывает схему PostgreSQL 16 проекта FLOW так, как её создают Flyway-миграции
`backend/src/main/resources/db/migration/V1…V23`. Каждое утверждение ниже опирается на конкретную миграцию
(номер указан в скобках) или на класс бэкенда, который эту схему использует.

| Миграция | Что создаёт |
| --- | --- |
| `V1__init` | Пустой baseline (`SELECT 1`) |
| `V2__create_identity_schema` | Функция `set_updated_at()`, таблицы `study_groups`, `users` |
| `V3__create_learning_schema` | `btree_gist`, `uq_users_id_role`, куратор группы, `subjects`, `rooms`, `course_offerings`, `lessons` + 3 `EXCLUDE` |
| `V4__restrict_course_deletion_with_lessons` | FK `lessons → course_offerings`: `ON DELETE CASCADE` заменён на `RESTRICT` |
| `V5__create_tasks_schema` | `tasks`, `task_assignments`, `task_status_history`, триггеры статусов |
| `V6__add_task_grading` | `max_score`, `weight`, `score`, таблица `course_grading_policies` |
| `V7__create_analytics_views_and_risk_scores` | Представления `v_task_features`, `v_calendar_items`, таблица `task_risk_scores` |
| `V8__create_notifications` | `notifications` |
| `V9__create_calendar_events` | `calendar_events`, `v_calendar_items` пересоздаётся (добавлены события) |
| `V10__create_notes` | `pg_trgm`, `notes` + триграммный GIN-индекс |
| `V11__create_community` | `chats`, `chat_messages` |
| `V12__create_feed` | `posts`, `post_likes`, `follows` |
| `V13__create_course_materials` | `course_materials` |
| `V14__create_payment_entries` | `payment_entries` (журнал оплат) |
| `V15__add_description_to_calendar_items_view` | `v_calendar_items` отдаёт описание события |
| `V16__add_note_pin_and_tags` | `notes.pinned`, таблица `note_tags` (теги заметок) |
| `V17__create_post_comments` | `post_comments` (комментарии к постам) |
| `V18__create_chat_read_markers` | `chat_read_markers` (счётчики непрочитанного) |
| `V19__extend_notification_triggers` | Новые типы уведомлений, `notifications.chat_id` / `post_id`, частичные уникальные индексы против дублей |
| `V20__create_attendance_records` | `attendance_records` (посещаемость: одна отметка на студента и занятие) |
| `V21__add_location_and_topic_to_calendar_items_view` | `v_calendar_items` отдаёт аудиторию (`location`) и тему (`topic`) занятия для экспорта в `.ics` |
| `V22__expand_v_task_features_v2` | `v_task_features` v2: 15 признаков ML вместо 10 (посещаемость, возвраты на доработку, пары до дедлайна, история по курсу) |
| `V23__add_submission_to_task_assignments` | `task_assignments.submission_link` (только `http(s)`, `CHECK`) и `submission_comment` (не пустой): что студент сдал на проверку |

Итого: **25 таблиц**, **2 представления**, **2 расширения**, **5 пользовательских функций**, **14 триггеров**
(12 × `trg_set_updated_at` и 2 триггера статусов задач).

---

## 1. ER-диаграмма

Показаны все 25 таблиц, первичные ключи (PK), внешние ключи (FK), уникальные ключи (UK) и ключевые колонки.
Служебные колонки `created_at`/`updated_at` опущены, если они не участвуют в логике.

```mermaid
erDiagram
    study_groups {
        bigint id PK
        varchar code UK
        bigint curator_id FK "composite FK (curator_id, curator_role)"
        varchar curator_role "always CURATOR"
    }
    users {
        bigint id PK
        varchar role "discriminator: STUDENT TEACHER CURATOR ADMIN"
        varchar email UK "unique on lower(email)"
        varchar password_hash
        varchar full_name
        bigint group_id FK "only STUDENT"
        varchar department "TEACHER required, CURATOR optional"
    }
    subjects {
        bigint id PK
        varchar name UK
    }
    rooms {
        bigint id PK
        varchar code UK
        int capacity
    }
    course_offerings {
        bigint id PK
        bigint group_id FK
        bigint subject_id FK
        bigint teacher_id FK "composite FK (teacher_id, teacher_role)"
        varchar teacher_role "always TEACHER"
    }
    lessons {
        bigint id PK
        varchar lesson_type "discriminator: LECTURE PRACTICE LAB_WORK EXAM"
        bigint course_offering_id FK "composite FK with group_id, teacher_id"
        bigint group_id "copy for EXCLUDE"
        bigint teacher_id "copy for EXCLUDE"
        bigint room_id FK
        timestamptz starts_at
        timestamptz ends_at
        tstzrange period "generated, half-open"
        varchar topic
    }
    course_grading_policies {
        bigint course_offering_id PK, FK
        varchar method "SIMPLE WEIGHTED BEST_N"
        int best_n
    }
    tasks {
        bigint id PK
        varchar kind "discriminator: PERSONAL TEACHER GROUP"
        varchar title
        bigint author_id FK "composite FK (author_id, author_role)"
        varchar author_role "generated from kind"
        bigint course_offering_id FK
        bigint lesson_id FK "composite FK (lesson_id, course_offering_id)"
        timestamptz deadline
        numeric max_score
        numeric weight
    }
    task_assignments {
        bigint id PK
        bigint task_id FK
        bigint student_id FK "composite FK (student_id, student_role)"
        varchar student_role "always STUDENT"
        varchar status "TODO IN_PROGRESS SUBMITTED DONE"
        numeric score
        varchar submission_link "http(s) only, V23"
        varchar submission_comment "V23"
    }
    task_status_history {
        bigint id PK
        bigint assignment_id FK
        varchar from_status
        varchar to_status
        timestamptz changed_at
    }
    task_risk_scores {
        bigint assignment_id PK, FK
        numeric probability
        varchar level "LOW MEDIUM HIGH"
        varchar scorer "RULE_BASED ONNX"
        timestamptz scored_at
    }
    notifications {
        bigint id PK
        bigint recipient_id FK
        varchar type
        varchar title
        bigint task_id FK
        bigint chat_id FK
        bigint post_id FK
        timestamptz read_at
    }
    calendar_events {
        bigint id PK
        varchar scope "PERSONAL GROUP COLLEGE"
        varchar title
        timestamptz starts_at
        timestamptz ends_at
        bigint owner_id FK
        bigint group_id FK "only GROUP scope"
    }
    notes {
        bigint id PK
        bigint owner_id FK
        varchar title
        varchar content
        bigint course_offering_id FK
    }
    note_tags {
        bigint note_id PK, FK
        varchar tag PK "lower, trimmed"
    }
    chats {
        bigint id PK
        varchar kind "GROUP DIRECT"
        bigint study_group_id FK, UK
        bigint user_low FK "UK with user_high"
        bigint user_high FK
    }
    chat_messages {
        bigint id PK
        bigint chat_id FK
        bigint author_id FK
        varchar body
    }
    chat_read_markers {
        bigint id PK
        bigint chat_id FK "UK with user_id"
        bigint user_id FK
        bigint last_read_message_id
    }
    posts {
        bigint id PK
        bigint author_id FK
        varchar body
    }
    post_comments {
        bigint id PK
        bigint post_id FK
        bigint author_id FK
        varchar body
    }
    post_likes {
        bigint post_id PK, FK
        bigint user_id PK, FK
    }
    follows {
        bigint follower_id PK, FK
        bigint author_id PK, FK
    }
    course_materials {
        bigint id PK
        bigint course_id FK
        bigint lesson_id FK "composite FK (lesson_id, course_id)"
        bigint author_id FK "composite FK (author_id, author_role)"
        varchar kind "FILE LINK"
        varchar url
    }
    attendance_records {
        bigint id PK
        bigint lesson_id FK
        bigint student_id FK "composite FK (student_id, student_role)"
        varchar status "PRESENT ABSENT LATE EXCUSED"
        varchar note
        bigint marked_by FK
    }
    payment_entries {
        bigint id PK
        bigint student_id FK "composite FK (student_id, student_role)"
        varchar kind "CHARGE PAYMENT"
        numeric amount
        varchar currency "always KGS"
    }

    study_groups |o--o{ users : "has students"
    users |o--o{ study_groups : "curates"
    study_groups ||--o{ course_offerings : "studies"
    subjects ||--o{ course_offerings : "taught as"
    users ||--o{ course_offerings : "teaches"
    course_offerings ||--o{ lessons : "scheduled as"
    rooms ||--o{ lessons : "hosts"
    course_offerings ||--o| course_grading_policies : "graded by"
    users ||--o{ tasks : "authors"
    course_offerings |o--o{ tasks : "contains"
    lessons |o--o{ tasks : "graded by task"
    tasks ||--o{ task_assignments : "assigned as"
    users ||--o{ task_assignments : "works on"
    task_assignments ||--o{ task_status_history : "history"
    task_assignments ||--o| task_risk_scores : "risk"
    users ||--o{ notifications : "receives"
    tasks |o--o{ notifications : "about"
    users ||--o{ calendar_events : "owns"
    study_groups |o--o{ calendar_events : "group event"
    users ||--o{ notes : "writes"
    course_offerings |o--o{ notes : "about course"
    notes ||--o{ note_tags : "tagged"
    study_groups |o--o| chats : "group chat"
    users |o--o{ chats : "direct low"
    users |o--o{ chats : "direct high"
    chats ||--o{ chat_messages : "contains"
    users ||--o{ chat_messages : "sends"
    chats ||--o{ chat_read_markers : "read by"
    users ||--o{ chat_read_markers : "reads"
    users ||--o{ posts : "publishes"
    posts ||--o{ post_likes : "liked"
    users ||--o{ post_likes : "likes"
    posts ||--o{ post_comments : "commented"
    users ||--o{ post_comments : "comments"
    users ||--o{ follows : "follower"
    users ||--o{ follows : "followed author"
    course_offerings ||--o{ course_materials : "has"
    lessons |o--o{ course_materials : "attached to"
    users ||--o{ course_materials : "uploads"
    users ||--o{ payment_entries : "ledger"
    lessons ||--o{ attendance_records : "attendance"
    users ||--o{ attendance_records : "is marked"
    users ||--o{ attendance_records : "marks"
```

### Представления (не таблицы, поэтому не на диаграмме)

| Представление | Миграция | Из каких таблиц | Кто читает |
| --- | --- | --- | --- |
| `v_task_features` | V7, пересоздано в V22 | `task_assignments`, `tasks`, `task_status_history`, `users`, `lessons`, `attendance_records` | `JdbcRiskFeatureSource` (инференс ML), `JdbcProgressQueries.weeklyTrend`, `ml/` (контракт признаков) |
| `v_calendar_items` | V7, пересоздано в V9, дополнено в V15 и V21 | `lessons`, `course_offerings`, `subjects`, `rooms`, `tasks`, `task_assignments`, `calendar_events` | `JdbcCalendarQueries` (календарь, блок «Ближайшее» на дашборде, экспорт `.ics`) |

---

## 2. Нормализация (3НФ) и целостность данных

### 2.1. Почему схема в 3НФ

- **1НФ.** Все значения атомарны: нет массивов, JSON-полей и списков через запятую. Многие-ко-многим вынесены в
  отдельные таблицы с составным PK: `post_likes (post_id, user_id)`, `follows (follower_id, author_id)` (V12).
- **2НФ.** Почти у всех таблиц суррогатный PK `GENERATED ALWAYS AS IDENTITY`, поэтому частичных зависимостей от
  части ключа нет. В таблицах с составным PK (`post_likes`, `follows`) единственный неключевой атрибут
  `created_at` зависит от всей пары.
- **3НФ.** Неключевые атрибуты зависят только от ключа. Справочные данные не дублируются: название предмета живёт
  в `subjects`, код группы в `study_groups`, а `course_offerings` хранит только FK.
  **Производные данные не хранятся:** баланс оплат (V14), прогресс за месяц, «сделано вовремя», признаки ML
  вычисляются запросами и представлениями.

**Осознанные и контролируемые отступления** (их стоит назвать на защите самим):

| Где | Что дублируется | Почему это безопасно |
| --- | --- | --- |
| `lessons.group_id`, `lessons.teacher_id` (V3) | Копии значений из `course_offerings` | `EXCLUDE` может использовать только колонки своей таблицы. Составной FK `(course_offering_id, group_id, teacher_id) → course_offerings (id, group_id, teacher_id)` с `ON UPDATE CASCADE` не даёт копиям разойтись с оригиналом: аномалия обновления невозможна. |
| `tasks.author_role` (V5) | Вычисляется из `kind` | `GENERATED ALWAYS AS (...) STORED`: колонку нельзя записать вручную, она всегда равна функции от `kind`. |
| `*_role` в `study_groups`, `course_offerings`, `task_assignments`, `course_materials`, `payment_entries` | Константа (`'TEACHER'`, `'STUDENT'`, …) | Закреплена `CHECK (x_role = '...')`; нужна только как вторая половина составного FK (см. 2.3). |

### 2.2. Иерархии через `SINGLE_TABLE` + `CHECK`

Три иерархии JPA хранятся каждая в одной таблице с колонкой-дискриминатором:

| Таблица | Дискриминатор | Подтипы в Java | Специфичные колонки и их `CHECK` |
| --- | --- | --- | --- |
| `users` (V2) | `role` | `Student`, `Teacher`, `Curator`, `Admin` | `chk_users_student_group`: `(role = 'STUDENT') = (group_id IS NOT NULL)`; `chk_users_teacher_department`: у преподавателя кафедра обязательна; `chk_users_department_owner`: кафедра только у TEACHER/CURATOR |
| `lessons` (V3) | `lesson_type` | `Lecture`, `Practice`, `LabWork`, `ExamLesson` | Своих колонок у подтипов нет; `chk_lessons_type`, `chk_lessons_time_order` |
| `tasks` (V5, V6) | `kind` | `PersonalTask`, `TeacherTask`, `GroupTask` (через `ReviewedTask`) | `chk_tasks_course_required`, `chk_tasks_deadline_required` (не-личная задача обязана иметь курс и дедлайн), `chk_tasks_lesson_only_for_teacher_task`, `chk_tasks_grading_only_for_reviewed` |

**Почему не `JOINED` и не `TABLE_PER_CLASS`:**
1. У подтипов почти нет собственных колонок (у `users` это только nullable `group_id` и `department`). Отдельная
   таблица на подтип состояла бы из одного `id`.
2. Запросы и аналитика идут без `JOIN`: `v_task_features`, `v_calendar_items`, `JdbcProgressQueries` читают `tasks`
   и `lessons` напрямую.
3. Внешние ключи ссылаются на одну таблицу (`users`, `tasks`, `lessons`), а не на одну из нескольких.

**Цена решения и как она закрыта.** В `SINGLE_TABLE` колонку подтипа нельзя объявить `NOT NULL` (у других подтипов
она пустая). Поэтому обязательность выражена условными `CHECK` вида `(role = 'STUDENT') = (group_id IS NOT NULL)`:
равенство двух булевых значений означает «тогда и только тогда». Те же инварианты продублированы в Java-конструкторах
(`Student.requireGroup`, `Teacher` через `requireText(department)`), но последнее слово за БД.

### 2.3. Составные внешние ключи: проверка роли и принадлежности

`CHECK` не может заглянуть в другую таблицу, поэтому правило «`teacher_id` должен указывать на преподавателя»
нельзя написать простым `CHECK`. Решение из V3:

```sql
ALTER TABLE users ADD CONSTRAINT uq_users_id_role UNIQUE (id, role);   -- V3

-- course_offerings (V3)
teacher_id   BIGINT      NOT NULL,
teacher_role VARCHAR(20) NOT NULL DEFAULT 'TEACHER',
CONSTRAINT chk_course_offerings_teacher_role CHECK (teacher_role = 'TEACHER'),
CONSTRAINT fk_course_offerings_teacher
    FOREIGN KEY (teacher_id, teacher_role) REFERENCES users (id, role) ON DELETE RESTRICT
```

Пара `(id, role)` уникальна, потому что уникален уже `id`; а FK по паре проходит, только если у пользователя
действительно нужная роль. Тот же приём используется во всех таблицах, где важна роль пользователя:

| Ссылающаяся таблица | Колонки FK | Требуемая роль | Миграция |
| --- | --- | --- | --- |
| `study_groups` | `(curator_id, curator_role)` | `CURATOR` | V3 |
| `course_offerings` | `(teacher_id, teacher_role)` | `TEACHER` | V3 |
| `tasks` | `(author_id, author_role)` | `STUDENT` для `PERSONAL`, иначе `TEACHER` (generated column) | V5 |
| `task_assignments` | `(student_id, student_role)` | `STUDENT` | V5 |
| `course_materials` | `(author_id, author_role)` | `TEACHER` | V13 |
| `payment_entries` | `(student_id, student_role)` | `STUDENT` | V14 |
| `attendance_records` | `(student_id, student_role)` | `STUDENT` | V20 |

Второй вариант того же приёма проверяет **принадлежность к одному курсу**:

- V5: `ALTER TABLE lessons ADD CONSTRAINT uq_lessons_id_course UNIQUE (id, course_offering_id)`.
- `tasks.fk_tasks_lesson (lesson_id, course_offering_id) → lessons (id, course_offering_id)`: задача может
  оценивать только занятие **своего** курса.
- V13: `course_materials.fk_course_materials_lesson (lesson_id, course_id) → lessons (id, course_offering_id)`:
  материал прикрепляется только к занятию своего курса.
- V3: `lessons (course_offering_id, group_id, teacher_id) → course_offerings (id, group_id, teacher_id)`:
  копии `group_id`/`teacher_id` в занятии всегда равны значениям курса.

Тонкость V3 и V13: `ON DELETE SET NULL (curator_id)` и `ON DELETE SET NULL (lesson_id)` со **списком колонок**
(возможность PostgreSQL 15+). Обычный `SET NULL` обнулил бы обе колонки составного ключа, включая
`curator_role NOT NULL` или `course_id NOT NULL`, и удаление упало бы. Со списком обнуляется только ссылка.

### 2.4. Почему в `payment_entries` нет колонки `balance`

V14 описывает журнал оплат как **append-only ledger**: строки только добавляются (`CHARGE` начисляет администратор,
`PAYMENT` вносит студент). Баланс не хранится, потому что это производное значение: «начислено − оплачено».
Хранимый баланс создал бы транзитивную зависимость (нарушение 3НФ) и риск рассинхронизации при любой ошибке или
гонке. Он вычисляется одним проходом по индексу `ix_payment_entries_student_created`
(`learning/infra/JpaPaymentLedger.java`):

```sql
select coalesce(sum(amount) filter (where kind = 'CHARGE'), 0)  as total_charged,
       coalesce(sum(amount) filter (where kind = 'PAYMENT'), 0) as total_paid
from payment_entries
where student_id = :studentId
```

Сопутствующие ограничения V14: `chk_payment_entries_amount_positive` (`amount > 0`, знак задаёт `kind`),
`chk_payment_entries_currency` (`currency = 'KGS'`: складывать разные валюты в один баланс бессмысленно),
`NUMERIC(12, 2)` для денег (без ошибок округления `float`). Правило «нельзя заплатить больше долга» проверяется в
`PaymentBalance.requirePayable` под advisory-локом (раздел 3.3).

### 2.4.1. Почему в `attendance_records` нет процента посещаемости

V20 хранит только факты: одна строка = отметка одного студента на одном занятии (`PRESENT`, `LATE`, `EXCUSED`,
`ABSENT`). Процент, как и баланс оплат, производное значение: хранимый процент зависел бы от других строк
(транзитивная зависимость, нарушение 3НФ) и расходился бы с отметками после каждого исправления. Он считается при
чтении доменным объектом `AttendanceSummary`:

```
процент = (присутствовал + опоздал) / (всего отмечено − уважительные) × 100   (округление до целого)
```

Уважительный пропуск не считается ни посещением, ни прогулом; если засчитываемых отметок нет, процент `null`
(на экране «—»). Как статус влияет на процент, решает сам `AttendanceStatus` (`countsAsAttended()`, `isExcused()`).

Прочие правила V20:
- `uq_attendance_records_lesson_student UNIQUE (lesson_id, student_id)`: одна отметка на студента и занятие.
  На этом построен идемпотентный `PUT /api/lessons/{id}/attendance`: повторная отметка обновляет строку
  (`AttendanceRecord.remark`), а не создаёт вторую. Индекс заодно обслуживает «все отметки занятия».
- `chk_attendance_records_status`: те же четыре значения, что в Java-enum `AttendanceStatus`.
- Что студент учится в группе занятия, проверяет `AttendanceService`, а не FK: при переводе в другую группу
  ограничение на `users.group_id` сломало бы историю посещаемости.
- Отмечать можно только начавшееся занятие и только преподавателю курса (`AttendanceRecord`, `CourseAccessGuard`).

### 2.5. Сводная таблица политик `ON DELETE`

| Таблица.колонки | Ссылается на | `ON DELETE` | Миграция | Смысл |
| --- | --- | --- | --- | --- |
| `users.group_id` | `study_groups` | `RESTRICT` | V2 | Нельзя удалить группу, в которой есть студенты |
| `study_groups.(curator_id, curator_role)` | `users (id, role)` | `SET NULL (curator_id)` | V3 | Удаление куратора только снимает привязку |
| `course_offerings.group_id` | `study_groups` | `RESTRICT` | V3 | Группа с курсами не удаляется |
| `course_offerings.subject_id` | `subjects` | `RESTRICT` | V3 | Предмет в учебном плане не удаляется |
| `course_offerings.(teacher_id, teacher_role)` | `users (id, role)` | `RESTRICT` | V3 | Нельзя удалить преподавателя с курсами |
| `lessons.(course_offering_id, group_id, teacher_id)` | `course_offerings` | ~~`CASCADE`~~ → `RESTRICT`, `ON UPDATE CASCADE` | V3 → V4 | Курс с расписанием не исчезает молча (V4); смена преподавателя курса переносится на занятия |
| `lessons.room_id` | `rooms` | `RESTRICT` | V3 | Аудитория с занятиями не удаляется |
| `tasks.course_offering_id` | `course_offerings` | `RESTRICT` | V5 | Курс с задачами не удаляется |
| `tasks.(author_id, author_role)` | `users (id, role)` | `RESTRICT` | V5 | Автор задач не удаляется |
| `tasks.(lesson_id, course_offering_id)` | `lessons (id, course_offering_id)` | `RESTRICT` | V5 | Оцениваемое занятие не удаляется |
| `task_assignments.task_id` | `tasks` | `CASCADE` | V5 | Назначение не живёт без задачи (агрегат) |
| `task_assignments.(student_id, student_role)` | `users (id, role)` | `CASCADE` | V5 | Назначения уходят вместе со студентом |
| `task_status_history.assignment_id` | `task_assignments` | `CASCADE` | V5 | История принадлежит назначению |
| `course_grading_policies.course_offering_id` | `course_offerings` | `CASCADE` | V6 | Расширение курса 1:1 |
| `task_risk_scores.assignment_id` | `task_assignments` | `CASCADE` | V7 | Оценка риска принадлежит назначению |
| `notifications.recipient_id` | `users` | `CASCADE` | V8 | Уведомления получателя |
| `notifications.task_id` | `tasks` | `CASCADE` | V8 | «Уведомление исчезает вместе с задачей» |
| `notifications.chat_id` | `chats` | `CASCADE` | V19 | Уведомление о сообщении исчезает вместе с чатом |
| `notifications.post_id` | `posts` | `CASCADE` | V19 | Уведомление о комментарии исчезает вместе с постом |
| `calendar_events.owner_id` | `users` | `CASCADE` | V9 | События владельца |
| `calendar_events.group_id` | `study_groups` | `CASCADE` | V9 | Групповые события группы |
| `notes.owner_id` | `users` | `CASCADE` | V10 | Личные заметки |
| `notes.course_offering_id` | `course_offerings` | `SET NULL` | V10 | Заметка переживает курс, теряется только ссылка |
| `chats.study_group_id` | `study_groups` | `CASCADE` | V11 | Чат группы |
| `chats.user_low`, `chats.user_high` | `users` | `CASCADE` | V11 | Личный чат участников |
| `chat_messages.chat_id` | `chats` | `CASCADE` | V11 | Сообщения чата |
| `chat_messages.author_id` | `users` | `CASCADE` | V11 | Сообщения автора |
| `posts.author_id` | `users` | `CASCADE` | V12 | Посты автора |
| `post_likes.post_id` / `user_id` | `posts` / `users` | `CASCADE` | V12 | Лайки |
| `follows.follower_id` / `author_id` | `users` | `CASCADE` | V12 | Подписки |
| `course_materials.course_id` | `course_offerings` | `CASCADE` | V13 | Материалы курса |
| `course_materials.(author_id, author_role)` | `users (id, role)` | `RESTRICT` | V13 | Автор материалов не удаляется |
| `course_materials.(lesson_id, course_id)` | `lessons (id, course_offering_id)` | `SET NULL (lesson_id)` | V13 | Материал остаётся в курсе без привязки к занятию |
| `payment_entries.(student_id, student_role)` | `users (id, role)` | `CASCADE` | V14 | Журнал оплат студента |
| `attendance_records.lesson_id` | `lessons` | `CASCADE` | V20 | Отметки принадлежат занятию |
| `attendance_records.(student_id, student_role)` | `users (id, role)` | `CASCADE` | V20 | Посещаемость уходит вместе со студентом |
| `attendance_records.marked_by` | `users` | `RESTRICT` | V20 | Не теряем, кто поставил отметку |

**Логика выбора.** `RESTRICT` стоит на «учебном каркасе» (группы, предметы, аудитории, курсы, занятия,
преподаватели): его потеря разрушила бы расписание и оценки, поэтому БД требует явного удаления зависимостей.
`CASCADE` стоит на данных, принадлежащих одному владельцу (назначения, история, уведомления, заметки, чаты, лайки).
`SET NULL` стоит на необязательных ссылках, без которых запись остаётся осмысленной. Ошибка `RESTRICT` превращается
в HTTP 409 в `GlobalExceptionHandler.handleDataIntegrity`.

### 2.6. Прочие ограничения целостности

- **Пустые строки запрещены** во всех обязательных текстах: `CHECK (btrim(x) <> '')` (`users`, `subjects`, `rooms`,
  `tasks`, `notifications`, `calendar_events`, `notes`, `chat_messages`, `posts`, `course_materials`).
- **Уникальный email без учёта регистра:** функциональный индекс `ux_users_email_lower ON users (lower(email))` (V2).
- **Форма личного чата** (V11): `chk_chats_direct_shape` требует `user_low < user_high`, а `uq_chats_direct_pair`
  делает пару уникальной. Поэтому чаты «A→B» и «B→A» физически одна строка (`ChatFactory.directChat` упорядочивает id).
- **Нельзя подписаться на себя:** `chk_follows_not_self` (V12). **Нельзя лайкнуть дважды:** PK `post_likes` (V12).
- **Оценка только принятой работе:** `chk_task_assignments_score_only_when_done` (V6). Правило `score <= max_score`
  затрагивает две таблицы и проверяется в Java (`ReviewedTask.requireValidScore`).
- **`BEST_N` требует N:** `chk_course_grading_policies_best_n` (V6).
- **URL материалов:** `chk_course_materials_url_http CHECK (url ~* '^https?://')` (V13).
- **Вероятность риска в [0, 1]:** `chk_task_risk_scores_probability` (V7).
- **Одна отметка посещаемости на студента и занятие:** `uq_attendance_records_lesson_student` (V20); пустой
  комментарий запрещён `chk_attendance_records_note_not_blank`.
- **Ссылка на сданную работу только `http(s)` без пробелов:** `chk_task_assignments_submission_link`
  (`submission_link ~* '^https?://[^[:space:]]+$'`, V23), поэтому `javascript:` и `file:` не попадут к проверяющему;
  пустой комментарий к сдаче запрещён `chk_task_assignments_submission_comment_not_blank`. Обе колонки необязательные.

---

## 3. Продвинутые возможности PostgreSQL 16

### 3.1. Расширения

#### `btree_gist` + `EXCLUDE USING gist` (V3): нет накладок в расписании

```sql
CREATE EXTENSION IF NOT EXISTS btree_gist;

period TSTZRANGE NOT NULL GENERATED ALWAYS AS (tstzrange(starts_at, ends_at, '[)')) STORED,
CONSTRAINT ex_lessons_room_overlap    EXCLUDE USING gist (room_id    WITH =, period WITH &&),
CONSTRAINT ex_lessons_group_overlap   EXCLUDE USING gist (group_id   WITH =, period WITH &&),
CONSTRAINT ex_lessons_teacher_overlap EXCLUDE USING gist (teacher_id WITH =, period WITH &&)
```

- **Зачем бизнесу:** одна аудитория, одна группа и один преподаватель не могут оказаться на двух занятиях
  одновременно. Проверка в Java (`SELECT`, потом `INSERT`) не спасает от двух параллельных запросов администратора;
  ограничение в БД атомарно.
- **Почему нужен `btree_gist`:** GiST сам по себе не умеет оператор `=` для `bigint`. Расширение добавляет его, и
  один индекс сочетает «тот же id» и «периоды пересекаются» (`&&`).
- **Полуоткрытый интервал `[)`:** занятие до 12:00 не конфликтует с занятием с 12:00. Та же семантика в Java:
  `Lesson.overlaps`.
- **Generated column `period`** вычисляется из `starts_at`/`ends_at`, поэтому Java его не пишет и не маппит.
- **Обработка ошибок:** `learning/application/ScheduleConflicts.java` по имени ограничения
  (`ex_lessons_room_overlap` и др.) выдаёт понятное сообщение («Аудитория уже занята в это время»).
- GiST-индексы под `EXCLUDE` заодно ускоряют выборку расписания по группе/преподавателю/аудитории и периоду.
- Тесты: `LearningSchemaIT` и `LearningRepositoryIT` (настоящая PostgreSQL), `ScheduleConflictsTest` (сообщения),
  `LessonContractTest` (`overlaps` в Java).

#### `pg_trgm` (V10): поиск по заметкам

```sql
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE INDEX ix_notes_search_trgm ON notes USING gin ((title || ' ' || coalesce(content, '')) gin_trgm_ops);
```

- **Зачем бизнесу:** поиск заметки по фрагменту слова в заголовке или тексте.
- B-tree не помогает при `ILIKE '%текст%'` (ведущий `%`). Триграммный GIN-индекс разбивает строку на тройки
  символов и находит кандидатов без полного сканирования.
- Запрос в `notes/infra/JdbcNoteSearch.java` использует **то же выражение**, что и индекс, иначе планировщик
  индекс не применит: `(title || ' ' || coalesce(content, '')) ILIKE :pattern ESCAPE '\'`. Спецсимволы `%`/`_`
  во вводе пользователя экранируются. Тест: `NoteSearchIT`.

### 3.2. Триггеры

#### `trg_set_updated_at` (V2, далее во всех миграциях)

Одна функция `set_updated_at()` (`NEW.updated_at := now()`) и триггер `BEFORE UPDATE … FOR EACH ROW` на 12 таблицах:
`study_groups`, `users` (V2), `subjects`, `rooms`, `course_offerings`, `lessons` (V3), `tasks`, `task_assignments`
(V5), `course_grading_policies` (V6), `calendar_events` (V9), `notes` (V10), `attendance_records` (V20).
Колонка `updated_at` намеренно **не маппится** в JPA (см. javadoc `User`, `Lesson`, `Task`): ею владеет БД, и время
изменения верно даже при обновлении в обход приложения.

#### Триггеры статусов задач (V5): State-машина в БД + история

| Объект | Тип | Что делает |
| --- | --- | --- |
| `task_status_transition_allowed(from, to, review_required)` | `IMMUTABLE` SQL-функция | Матрица переходов: `TODO→IN_PROGRESS`; `IN_PROGRESS→SUBMITTED` (если нужна проверка) или `→DONE`; `SUBMITTED→DONE/IN_PROGRESS` (только с проверкой); из `DONE` никуда |
| `task_kind_requires_review(kind)` | `IMMUTABLE` SQL-функция | `kind <> 'PERSONAL'`, зеркало `Task.requiresReview()` |
| `trg_task_assignments_check_status` | `BEFORE INSERT OR UPDATE OF status` | Новое назначение только в `TODO`; запрещённый переход → `RAISE EXCEPTION … ERRCODE 'check_violation', CONSTRAINT 'chk_task_assignments_transition'` |
| `trg_task_assignments_status_history` | `AFTER INSERT OR UPDATE OF status` | Пишет строку в `task_status_history` (`from_status = NULL` для начального `TODO`) |

- **Зачем бизнесу:** нельзя «перепрыгнуть» проверку преподавателя или вернуть принятую работу, даже через прямой
  SQL. История статусов пишется только триггером и поэтому полна; на ней построены признаки ML (время в статусе,
  момент принятия работы).
- **Синхронность с Java:** та же матрица в `tasks/domain/TaskStatus.java`. Тест
  `tasks/infra/TaskStatusTransitionIT` перебирает **все пары статусов для каждого вида задачи** и сверяет решение
  Java и триггера. Менять матрицу можно только синхронно: enum + новая миграция + тест.
- Следствие для JPA: Hibernate при flush пишет только итоговое значение, поэтому сервис сохраняет назначение после
  каждого шага (`saveAndFlush`), иначе два шага подряд выглядели бы как запрещённый прыжок (javadoc
  `TaskAssignment`).

### 3.3. Транзакционная защита от гонок

#### `pg_advisory_xact_lock` в оплатах (V14 + `JpaPaymentLedger`)

Сценарий гонки: долг 10 000, два параллельных платежа по 10 000. Оба читают баланс, оба видят долг 10 000, оба
проходят проверку, итог: переплата. Решение (`learning/application/PaymentService.pay`, `@Transactional`):

```java
ledger.lockStudent(studentId);                 // select 1 from pg_advisory_xact_lock(:studentId)
PaymentBalance balance = ledger.balanceOf(studentId);
balance.requirePayable(payment.getAmount());
ledger.save(payment);
```

- Лок **транзакционный**: снимается автоматически при `COMMIT`/`ROLLBACK`, забыть его снять невозможно.
- Лок ставится на «счёт студента» (ключ = `student_id`), а не на строки. Поэтому он работает и для самого первого
  платежа, когда строк для `SELECT … FOR UPDATE` ещё нет.
- Второй платёж ждёт первого, затем видит его строку и проверяется против нового долга.
- Тест: `learning/application/PaymentTransactionIT`.

#### `INSERT … ON CONFLICT DO NOTHING` в чатах (V11 + `JpaChatRepository`)

Чат группы и личный чат создаются лениво при первом обращении. Два одновременных запроса могли бы создать два чата.

```sql
INSERT INTO chats (kind, study_group_id, user_low, user_high, created_at)
VALUES (CAST(:kind AS varchar), CAST(:groupId AS bigint), CAST(:userLow AS bigint), CAST(:userHigh AS bigint), :createdAt)
ON CONFLICT DO NOTHING
```

- Срабатывает на обоих уникальных ограничениях: `uq_chats_study_group` и `uq_chats_direct_pair`.
- Если параллельная транзакция уже вставила такой же чат, но ещё не закоммитила, оператор ждёт её, поэтому сразу
  после него чат можно прочитать.
- `CAST` нужны, потому что PostgreSQL не выводит тип голого `NULL`-параметра.
- Тест: `community/application/ChatCreationConcurrencyIT`.

Тот же приём используется ещё в трёх местах: повторный лайк и повторная подписка (`feed/infra/JdbcFeedStore`,
`ON CONFLICT DO NOTHING` по PK `post_likes`/`follows`) и сохранение оценки риска
(`assistant/infra/JdbcRiskScoreRepository`, `ON CONFLICT (assignment_id) DO UPDATE`, то есть upsert «последней
оценки» без гонки «прочитать, потом вставить или обновить»).

### 3.4. Представления и нативная аналитика

#### `v_task_features` (V7 → V22): единый источник признаков ML

Одна строка на назначение с дедлайном: 15 признаков (v2, V22) + метка `missed_deadline`. Признаки 1–10 появились в V7,
11–15 добавлены в V22 в конец списка признаков; `missed_deadline` осталась последней колонкой.

| # | Признак | Как вычисляется |
| --- | --- | --- |
| 1 | `days_given` | `deadline − tasks.created_at`, в днях |
| 2 | `hours_left` | `deadline − now()`, в часах (отрицательно = просрочено) |
| 3 | `status_rank` | `TODO 0, IN_PROGRESS 1, SUBMITTED 2, DONE 3` |
| 4 | `hours_in_status` | `now() −` последняя смена статуса из `task_status_history` |
| 5 | `is_group` | 1 для `GROUP` |
| 6 | `is_graded` | 1, если есть `max_score` |
| 7 | `weight` | вес задачи (1 для личных) |
| 8 | `parallel_load` | другие открытые назначения студента с дедлайном в пределах ±3 дней |
| 9 | `past_late_ratio` | доля прошлых назначений студента, сорванных по дедлайну (0 без истории) |
| 10 | `past_score_ratio` | средний `score / max_score` прошлых оценённых работ (1 без истории) |
| 11 | `attendance_rate_30d` | `(PRESENT + LATE) / (все отметки − EXCUSED)` за 30 дней до среза (1 без отметок) |
| 12 | `recent_absent_count` | число `ABSENT` за 14 дней до среза (0 без отметок) |
| 13 | `rework_count` | переходы `SUBMITTED → IN_PROGRESS` этого назначения до среза (работу вернули на доработку) |
| 14 | `lessons_until_deadline` | занятия группы студента на `[now(), deadline]` (0, если дедлайн прошёл) |
| 15 | `course_past_score_ratio` | средний `score / max_score` прошлых работ **по этому курсу**; иначе `past_score_ratio`, иначе 1 |

Метка: `missed_deadline = 1`, если работа принята (`DONE`) позже дедлайна или не принята к моменту, когда дедлайн
прошёл; `0`, если принята вовремя; `NULL`, пока дедлайн не наступил и работа не принята.

**Защита от утечки будущего.** Все исторические признаки (9–13, 15) смотрят только до «среза»
`cutoff = least(b.deadline, now())`: для открытой задачи это «сейчас», для прошедшей это её дедлайн.

```sql
AND o.deadline < b.cutoff                                         -- 9, 10, 15: прошлые назначения
AND l.starts_at >= b.cutoff - INTERVAL '30 days' AND l.starts_at < b.cutoff   -- 11, 12: отметки посещаемости
AND h.changed_at <= b.cutoff                                      -- 13: возвраты на доработку
```

V22 вычисляет историю через `LEFT JOIN LATERAL` (один подзапрос на строку для пары «доля просрочек / средний
балл», ещё один для курса и один для посещаемости), а не повторяет коррелированные подзапросы для каждого признака.
Представление пересоздаётся через `DROP VIEW` + `CREATE VIEW`: `CREATE OR REPLACE VIEW` умеет только дописывать
колонки после существующих, то есть поставил бы новые признаки после `missed_deadline`. От представления в БД ничего
не зависит, поэтому `DROP` без `CASCADE` безопасен (и упадёт, если зависимость появится).

То есть дедлайн другого назначения должен уже пройти и лежать раньше дедлайна текущей строки. Обучающая строка не
видит исходы, которые на момент её дедлайна ещё не были известны. Момент принятия работы берётся из
`task_status_history` (первый переход в `DONE`), а не из текущего статуса.

Ограничение, о котором стоит сказать честно: признаки `hours_left`, `hours_in_status`, `status_rank` и
`lessons_until_deadline` считаются относительно `now()` и текущего статуса. Для инференса по открытым задачам это и нужно, но для обучения на реальной
истории понадобились бы снимки признаков на момент прогноза. Сейчас модель обучена на синтетике (`ml/generate.py`),
поэтому это ограничение на текущие метрики не влияет.

**Контракт.** Порядок колонок совпадает с `ml/features.json` и `RiskFeatures.NAMES`; `JdbcRiskFeatureSource` строит
`SELECT` из `RiskFeatures.NAMES`. Тест `RiskFeaturesContractIT` сверяет имена, порядок и тип `double precision`
колонок представления через `information_schema`. Тест `AnalyticsViewsIT` проверяет значения на известных данных,
включая каждый признак v2 и то, что отметки и возвраты после среза не попадают в признаки.

#### `v_calendar_items` (V7 → V9 → V15 → V21): одна лента времени

`UNION ALL` трёх источников с одинаковым набором колонок: занятия (`LESSON`), дедлайны назначений
(`TASK_DEADLINE`), события календаря (`EVENT`, добавлены в V9). V9 использует `CREATE OR REPLACE VIEW`, а он
разрешает только добавлять колонки и не менять их типы. Поэтому `e.scope::varchar(20) AS subtype` приводится к
типу из V7. Видимость строки определяется колонками `group_id`, `teacher_id`, `student_id`, `author_id`; фильтрация
по пользователю делается в `calendar/infra/JdbcCalendarQueries` (CTE `visible`). Тесты: `CalendarQueriesIT`,
`CalendarApiIT`.

V15 и V21 тоже дописывают колонки в конец (`description`; `location` = код аудитории и `topic` = тема занятия,
NULL для дедлайнов и событий). По ним `GET /api/calendar/export.ics` собирает файл iCalendar (RFC 5545,
`calendar/application/IcsCalendar`): та же видимость, что и в календаре, без второго запроса в модуль learning.

#### Нативная аналитика «Прогресс»: `JdbcClient` + CTE + оконные функции

Все аналитические запросы лежат в `analytics/infra/JdbcProgressQueries.java`, только читают данные и используют
именованные параметры (`:studentId`, `:tz`, …). Часовой пояс берётся из `flow.timezone` (`Asia/Bishkek`).

| Метод | Приёмы SQL | Что считает |
| --- | --- | --- |
| `monthProgress` | CTE `due`, `count(*) FILTER (WHERE status = 'DONE')` | Сделано / всего за месяц |
| `weekLoad` | `generate_series` по 7 дням + `LEFT JOIN` | Нагрузка по дням недели, **включая дни без дедлайнов** (нули, а не дыры в графике) |
| `weeklyTrend` | `generate_series` по неделям, чтение `v_task_features`, `sum(...) OVER (ORDER BY week_start)`, `lag(...) OVER (...)` | Сделано вовремя по неделям, накопительный итог и изменение к прошлой неделе |
| `courseProgress` | Три CTE (`course_work`, `per_student`, `group_average`), `avg`, `round` | Мой процент по курсу в сравнении со средним по группе |

Приёмы с часовым поясом:
- Фильтр периода: `t.deadline >= CAST(:from AS date)::timestamp AT TIME ZONE :tz`. Граница переводится в `timestamptz`,
  а колонка остаётся «голой», поэтому работает индекс `ix_tasks_deadline`.
- Группировка: `CAST(t.deadline AT TIME ZONE :tz AS date)` и `date_trunc('week', f.deadline AT TIME ZONE :tz)`.
  Дедлайн 23:30 по Бишкеку попадает в «свой» день, а не в соседний по UTC.
- `weeklyTrend` берёт «вовремя» из `v_task_features.missed_deadline = 0`: экран и модель одинаково понимают
  «опоздание».

Тесты: `ProgressQueriesIT` (Testcontainers, известные данные), `ProgressApiIT`.

### 3.5. Другие возможности PostgreSQL в схеме

- `GENERATED ALWAYS AS IDENTITY` вместо `SERIAL` для всех суррогатных ключей.
- Генерируемые колонки `STORED`: `lessons.period`, `tasks.author_role`.
- Частичные индексы: `ix_tasks_deadline … WHERE deadline IS NOT NULL` (V7), `ix_notifications_recipient_unread …
  WHERE read_at IS NULL` (V8, счётчик «колокольчика» опрашивается постоянно).
- Частичные **уникальные** индексы как правило дедупликации (V19): `ux_notifications_deadline_soon (recipient_id,
  task_id) WHERE type = 'DEADLINE_SOON'` (одно напоминание на задачу, задача по расписанию идемпотентна),
  `ux_notifications_unread_message` / `ux_notifications_unread_comment` (одна непрочитанная строка на чат / пост).
  Приложение вставляет такие уведомления через `INSERT … ON CONFLICT DO NOTHING`.
- `ON DELETE SET NULL (column_list)` (PostgreSQL 15+): V3, V13.
- `NUMERIC(p, s)` для денег, баллов и вероятностей; `TIMESTAMPTZ` для всех моментов времени.

---

## 4. Каталог индексов

Помимо индексов, которые PostgreSQL создаёт сам для `PRIMARY KEY`, `UNIQUE` и `EXCLUDE`:

| Индекс | Таблица и колонки | Миграция | Для какого запроса |
| --- | --- | --- | --- |
| `ux_users_email_lower` | `users (lower(email))`, unique | V2 | Вход по email без учёта регистра |
| `ix_users_group_id` | `users (group_id)` | V2 | Студенты группы |
| `ix_study_groups_curator_id` | `study_groups (curator_id)` | V3 | Группы куратора |
| `ix_course_offerings_subject_id` | `course_offerings (subject_id)` | V3 | FK-индекс |
| `ix_course_offerings_teacher_id` | `course_offerings (teacher_id)` | V3 | Курсы преподавателя |
| `ex_lessons_*_overlap` (3 шт.) | GiST `(room_id / group_id / teacher_id, period)` | V3 | `EXCLUDE` + расписание по периоду |
| `ix_lessons_course_offering_id` | `lessons (course_offering_id)` | V3 | Занятия курса |
| `ix_tasks_author_id` | `tasks (author_id)` | V5 | Задачи преподавателя |
| `ix_tasks_course_offering_id` | `tasks (course_offering_id)` | V5 | Задачи курса |
| `ix_tasks_lesson_id` | `tasks (lesson_id)` | V5 | FK-индекс |
| `ix_task_assignments_student_status` | `task_assignments (student_id, status)` | V5 | «Мои задачи» с фильтром статуса |
| `ix_task_status_history_assignment` | `task_status_history (assignment_id, changed_at)` | V5 | История и признаки в `v_task_features` |
| `ix_task_risk_scores_level` | `task_risk_scores (level)` | V7 | «Задачи с высоким риском» |
| `ix_tasks_deadline` | `tasks (deadline) WHERE deadline IS NOT NULL` | V7 | Календарь и аналитика по периоду |
| `ix_notifications_recipient_created` | `notifications (recipient_id, created_at DESC, id DESC)` | V8 | Лента уведомлений |
| `ix_notifications_recipient_unread` | `notifications (recipient_id) WHERE read_at IS NULL` | V8 | Счётчик непрочитанных |
| `ix_notifications_task_id` | `notifications (task_id)` | V8 | FK-индекс (каскад) |
| `ux_notifications_deadline_soon` | `notifications (recipient_id, task_id) WHERE type = 'DEADLINE_SOON'` | V19 | Уникальность: одно напоминание о дедлайне |
| `ux_notifications_unread_message`, `ux_notifications_unread_comment` | `notifications (recipient_id, chat_id / post_id) WHERE … AND read_at IS NULL` | V19 | Уникальность: одна непрочитанная строка на чат / пост |
| `ix_notifications_chat_id`, `ix_notifications_post_id` | `notifications (chat_id / post_id) WHERE … IS NOT NULL` | V19 | FK-индексы (каскад) |
| `ix_calendar_events_starts_at` | `calendar_events (starts_at)` | V9 | Календарь по периоду |
| `ix_calendar_events_owner_id`, `ix_calendar_events_group_id` | `calendar_events` | V9 | FK-индексы |
| `ix_notes_owner_updated` | `notes (owner_id, updated_at DESC)` | V10 | «Мои заметки», свежие сверху |
| `ix_notes_course_offering_id` | `notes (course_offering_id)` | V10 | FK-индекс |
| `ix_notes_search_trgm` | GIN `(title ‖ ' ' ‖ content) gin_trgm_ops` | V10 | Поиск `ILIKE '%…%'` |
| `ix_chats_user_high` | `chats (user_high)` | V11 | Личные чаты пользователя (`user_low` покрыт `uq_chats_direct_pair`) |
| `ix_chat_messages_chat_id` | `chat_messages (chat_id, id)` | V11 | Polling «сообщения после id N» |
| `ix_chat_messages_author_id` | `chat_messages (author_id)` | V11 | FK-индекс |
| `ix_posts_author_created` | `posts (author_id, created_at DESC)` | V12 | Посты автора |
| `ix_posts_created` | `posts (created_at DESC, id DESC)` | V12 | Общая лента |
| `ix_post_likes_user_id`, `ix_follows_author_id` | `post_likes (user_id)`, `follows (author_id)` | V12 | Обратная сторона составных PK |
| `ix_course_materials_course_created` | `course_materials (course_id, created_at DESC, id DESC)` | V13 | Вкладка «Материалы» |
| `ix_course_materials_author_id`, `ix_course_materials_lesson_id` | `course_materials` | V13 | FK-индексы |
| `ix_payment_entries_student_created` | `payment_entries (student_id, created_at DESC, id DESC)` | V14 | Журнал оплат и расчёт баланса |
| `ix_attendance_records_student_id` | `attendance_records (student_id)` | V20 | «Моя посещаемость», признаки посещаемости в `v_task_features` (V22) и FK-индекс (каскад) |
| `ix_attendance_records_marked_by` | `attendance_records (marked_by)` | V20 | FK-индекс (`RESTRICT` при удалении пользователя) |

Каждый FK покрыт индексом: собственным `ix_*` или первым столбцом `UNIQUE`/PK/GiST (например,
`task_assignments.task_id` покрыт `uq_task_assignments_task_student`, `lessons.room_id` покрыт GiST-индексом
`ex_lessons_room_overlap`). Иначе `CASCADE`/`RESTRICT` при удалении родителя сканировал бы всю дочернюю таблицу. Порядок `created_at DESC, id DESC` даёт стабильную пагинацию при одинаковом времени.

---

## 5. Вопросы, которые может задать комиссия

| Вопрос | Короткий ответ |
| --- | --- |
| Почему `SINGLE_TABLE`, а не `JOINED`? | У подтипов почти нет своих колонок; запросы и аналитика без `JOIN`; FK ссылаются на одну таблицу. Обязательность полей подтипов задана условными `CHECK`. |
| Как БД гарантирует, что `teacher_id` указывает на преподавателя? | Составной FK `(teacher_id, teacher_role) → users (id, role)` при `UNIQUE (id, role)` и `CHECK (teacher_role = 'TEACHER')`. |
| `lessons.group_id` нарушает 3НФ? | Формально да, это контролируемая денормализация ради `EXCLUDE`. Составной FK с `ON UPDATE CASCADE` делает расхождение невозможным. |
| Почему баланс не хранится? | Это производное значение; хранение дало бы транзитивную зависимость и риск рассинхронизации. Считается `SUM … FILTER` по индексу. |
| Почему не хранится процент посещаемости? | Производное значение (3НФ); считается `AttendanceSummary` из отметок. Хранение разошлось бы с отметками после исправления. |
| Как повторная отметка посещаемости не создаёт дубль? | `UNIQUE (lesson_id, student_id)` + upsert в сервисе: существующая строка обновляется. Повторный одинаковый `PUT` ничего не меняет. |
| Что будет при двух одновременных оплатах? | Второй ждёт `pg_advisory_xact_lock` первого, затем видит новую сумму долга. |
| Зачем дублировать матрицу статусов в БД? | Защита от обхода приложения и единый источник истории статусов. Синхронность проверяет `TaskStatusTransitionIT`. |
| Чем `EXCLUDE` лучше проверки в коде? | Атомарен: две параллельные транзакции не пройдут обе. Проверка «SELECT, потом INSERT» гонку не исключает. |
| Как не допустить утечки будущего в ML? | Исторические признаки берут только назначения с `deadline < least(b.deadline, now())`. |
