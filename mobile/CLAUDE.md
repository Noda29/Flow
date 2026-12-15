# CLAUDE.md — FLOW Mobile (Flutter)

Мобильный клиент FLOW для Android и iOS. Работает с тем же бэкендом, что и веб (`/api/**`, JWT).
Корневой `../CLAUDE.md` действует и здесь (общение по-русски, идентификаторы и коммиты по-английски, тексты UI по-русски, маленькие коммиты, ветка на задачу, никаких коммитов в `main`). Этот файл добавляет правила для мобильной части и **имеет приоритет внутри `mobile/`**.

Команда: **Эльдар, Бегайым, Дауд** работают параллельно. Правила ниже нужны, чтобы три ветки не конфликтовали.

## Стек (не менять)
- Flutter (stable, SDK из `pubspec.yaml`), Material через `package:material_ui/material_ui.dart` (не `package:flutter/material.dart`: он deprecated с Flutter 3.47).
- Состояние: `flutter_riverpod` (`Provider`, `FutureProvider`, `Notifier`/`AsyncNotifier`). Без `riverpod_generator`.
- Навигация: `go_router` (все маршруты в `lib/core/router/app_router.dart`, пути в `AppRoutes`).
- HTTP: `dio` только через `ApiClient` (`lib/core/api/api_client.dart`).
- Токен: `flutter_secure_storage` (через `TokenStorage`).
- Графики: `fl_chart`. Шрифт: `google_fonts` → **Manrope**. Даты и числа: `intl` (локаль `ru` уже инициализирована в `main.dart`).
- **Новые зависимости не добавлять.** Нужна библиотека → обсуждаем, добавляет владелец `core/` отдельным PR.

## API
- Базовый URL: `AppConfig.apiBaseUrl` =
  `String.fromEnvironment('API_BASE_URL', defaultValue: 'https://flow-production-4705c5c8.up.railway.app')`.
  Локальный бэкенд: `flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080` (эмулятор Android) или `http://<IP ноутбука>:8080` (телефон в той же сети).
- Пути всегда абсолютные от корня сервера: `api.get('/api/tasks/my')`. Абсолютных URL в фичах нет.
- `ApiClient` сам добавляет `Authorization: Bearer <token>`, превращает любую ошибку в `ApiException` (разобранный Spring `ProblemDetail`: `title`, `detail`, `status`, `errors`) и при 401 сбрасывает токен → роутер уводит на `/login`. В фичах **не ловить 401 и не трогать токен**.
- Списки с пагинацией: `PageResponse.fromJson(json, Item.fromJson)`, параметры `page`, `size`.
- **Источник правды по JSON-полям, URL и параметрам:** `frontend/src/api/generated/**` (модели `model/*.ts`, URL в файлах эндпоинтов) и `frontend/src/pages/**` (как веб использует данные, роли, подписи). Поля не выдумывать: нет в `generated/model` → нет в модели.
- Роли и доступ: `UserRole` и `AppArea` в `lib/core/auth/user.dart` (зеркало `frontend/src/auth/roles.ts`).

## Модели: без кодогенерации
**ЗАПРЕЩЕНО:** `build_runner`, `freezed`, `json_serializable`, `json_annotation`, любые `*.g.dart` / `*.freezed.dart`.
Только простые неизменяемые классы с ручным `fromJson` / `toJson`:

```dart
class TaskCard {
  const TaskCard({required this.id, required this.title, required this.status, this.deadline});

  final int id;
  final String title;
  final String status;          // TODO / IN_PROGRESS / SUBMITTED / DONE
  final DateTime? deadline;

  factory TaskCard.fromJson(Map<String, dynamic> json) => TaskCard(
        id: (json['id'] as num).toInt(),
        title: json['title'] as String? ?? '',
        status: json['status'] as String? ?? 'TODO',
        deadline: DateTime.tryParse(json['deadline'] as String? ?? '')?.toLocal(),
      );

  Map<String, dynamic> toJson() => {
        'id': id,
        'title': title,
        'status': status,
        'deadline': deadline?.toUtc().toIso8601String(),
      };
}
```
Числа читаем через `num` → `toInt()`/`toDouble()`, даты бэкенд шлёт в ISO-8601 (UTC), показываем в локальном времени.

## Дизайн
- Цвета, радиусы, тени, шрифт: **только** `lib/core/theme/` (`AppColors`, `AppRadii`, `AppShadows`, `AppTheme`), перенесённые из `docs/design/design-system.md`. Новых цветов и `Color(0x...)` в фичах нет.
- Подписи и цвета статусов задач, типов занятий, дедлайнов, оценок, календаря: `EntityStyles` и `FlowTone` (`app_colors.dart`). Свои `switch` по статусам не писать.
- Перед вёрсткой экрана открыть макет `docs/design/<экран>.jpg`. Ошибки макетов («17 из 5», дубли карточек) исправлять, как в вебе (раздел 6 design-system.md).
- Общие виджеты `lib/core/widgets/`: `FlowCard`, `FlowBadge` (`.taskStatus`, `.lessonType`), `FlowButton` (`primary/soft/outline/ghost`, `sm/md/lg`, `loading`), `AsyncStateView`, `LoadingView`/`Skeleton`, `EmptyView`, `ErrorView`, `StubScreen`, `FlowLogo`. Градиентный фон рисуется глобально (`FlowBackground` в `main.dart`), поэтому `Scaffold` в экранах прозрачный — не задавайте ему `backgroundColor`.

## Структура фичи
```
lib/features/<feature>/
├── data/          # <feature>_api.dart (вызовы ApiClient), models/*.dart (fromJson/toJson)
├── application/   # провайдеры Riverpod (FutureProvider / AsyncNotifier)
└── presentation/  # <feature>_screen.dart (класс уже подключён в роутере) и виджеты
test/features/<feature>/   # тесты фичи
```
- Экран не вызывает `ApiClient` напрямую: экран → провайдер → `<Feature>Api` → `ApiClient`.
- `<Feature>Api` получает `ApiClient` через `ref.watch(apiClientProvider)`; в тестах подменяется через `overrides`.
- Переходы: `context.go(AppRoutes.x)` / `context.push(AppRoutes.x)`. Строковых путей в фичах нет.
- Фичи не импортируют друг друга. Общее → в `core/` через владельца `core/` (Эльдар) отдельным PR.

## ЗАМОРОЖЕННЫЕ ФАЙЛЫ
В фича-ветках **нельзя менять**:
- `mobile/pubspec.yaml` (и `pubspec.lock`)
- `mobile/lib/main.dart`
- `mobile/lib/core/**`
- `mobile/CLAUDE.md`

Нужна правка в замороженном файле (новый маршрут, виджет, цвет, зависимость) → отдельная ветка `chore/mob-core-<что>` и отдельный PR от владельца `core/`, остальные делают rebase. Маршруты для всех экранов уже есть: экран заменяет свою заглушку `StubScreen` **в своём файле**, не трогая роутер. Вложенные экраны фичи (детали задачи и т. п.) открываются через `Navigator.of(context).push(MaterialPageRoute(...))` внутри фичи или добавляются в роутер через `core`-PR.

## Зоны ответственности (строго)
| Кто | Папки |
|---|---|
| **Эльдар** | `lib/core/**` (Этап 0, каркас), `features/auth/`, `features/progress/`, `features/assistant/`, `features/notifications/` |
| **Бегайым** | `features/dashboard/`, `features/learning/`, `features/profile/`; отдельным PR — полировка `core/theme/` (по согласованию с Эльдаром) |
| **Дауд** | `features/tasks/`, `features/notes/`, `features/feed/`, `features/community/`, `features/calendar/` |

Чужие папки не редактировать. Нашёл баг у другого — issue или сообщение владельцу.

## Ветки и PR
- Одна фича = одна ветка `feat/mob-<фича>` (`feat/mob-tasks`, `feat/mob-progress`) от свежего `main`, PR в `main`. Прямых коммитов в `main` нет.
- Коммиты: `feat(mobile-tasks): ...`, `test(mobile-tasks): ...`, `fix(mobile): ...`.
- Перед PR: `git fetch && git rebase origin/main`, затем проверки ниже.

## Команды (из папки `mobile/`)
```
flutter pub get
flutter analyze          # должно быть: No issues found!
flutter test             # все тесты зелёные
dart format lib test     # форматирование
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080
```
Windows: Flutter SDK лежит в `C:\dev\flutter\bin` (в PATH пользователя).

## Тесты
- Каталог `test/` повторяет `lib/` (`test/features/tasks/...`). Имена: `should_<результат>_when_<условие>`.
- Виджет-тесты: `ProviderContainer.test(overrides: [...])` + `UncontrolledProviderScope`, тема `AppTheme.light(useGoogleFonts: false)` (в тестах нет сети для Manrope). Готовые подмены: `InMemoryTokenStorage`, свой `Fake<Feature>Api implements <Feature>Api`. Пример: `test/features/auth/login_screen_test.dart`.
- Экран проверяется на телефоне 360×740: `tester.view.physicalSize = Size(720, 1480); tester.view.devicePixelRatio = 2;` — любой overflow роняет тест.
- Пока провайдер грузится, `Skeleton` пульсирует бесконечно: используйте `tester.pump()`, а не `pumpAndSettle()`.
- Сеть в тестах запрещена: никаких реальных запросов.

## Definition of Done экрана
1. Состояния **загрузка / пусто / ошибка** через `core/widgets/` (`AsyncStateView` или `LoadingView`/`EmptyView`/`ErrorView` с «Повторить»).
2. Нет overflow на ширине **360 px** (проверено тестом), текст не обрезается без `ellipsis`.
3. `flutter analyze` — **No issues found!**
4. Минимум **1 тест на фичу** (модель `fromJson` или виджет-тест экрана), `flutter test` зелёный.
5. Цвета и стили только из `core/theme/`, данные только по контракту `frontend/src/api/generated`.
6. Отдельная ветка `feat/mob-<фича>`, PR в `main`, замороженные файлы не изменены (`git diff --stat origin/main -- mobile/pubspec.yaml mobile/lib/main.dart mobile/lib/core mobile/CLAUDE.md` пустой).

## Нельзя
- Кодогенерация (`build_runner`, `freezed`, `json_serializable`).
- `print` (используйте `debugPrint` только для отладки и удаляйте перед PR).
- Хранить токен где-либо, кроме `TokenStorage`; логировать токен и пароли.
- Абсолютные URL и `Dio()` в фичах (только `ApiClient`).
- Править замороженные файлы и чужие папки в фича-ветке.
