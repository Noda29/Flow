import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/dashboard/data/dashboard_api.dart';
import 'package:flow_mobile/features/dashboard/data/models/dashboard.dart';
import 'package:flow_mobile/features/dashboard/presentation/dashboard_screen.dart';
import 'package:flow_mobile/features/dashboard/presentation/widgets/dashboard_cards.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_dashboard_api.dart';

final _student = Dashboard(
  fullName: 'Бегайым Кенешбекова',
  role: 'STUDENT',
  sections: const {
    'SCHEDULE',
    'MY_TASKS',
    'CHATS',
    'UPCOMING',
    'PROGRESS',
    'RISKS',
  },
  todaySchedule: [
    DashboardLesson(
      startsAt: DateTime(2026, 12, 17, 10),
      endsAt: DateTime(2026, 12, 17, 11, 30),
      subjectName:
          'Объектно-ориентированное программирование на Java и Kotlin',
      type: 'LECTURE',
      roomCode: '209',
    ),
  ],
  myTasks: [
    DashboardTask(
      taskId: 1,
      title: 'Анализ финансовой отчётности с очень длинным названием задачи',
      status: 'IN_PROGRESS',
      author: 'Кылычбекова Гузель Асановна',
      deadline: DateTime(2026, 12, 20, 18),
    ),
  ],
  chats: const [
    DashboardChat(
      chatId: 1,
      title: 'D-23-2',
      lastMessage: 'Азамат: прикрепил новый файл к лабораторной работе',
    ),
  ],
  upcoming: [
    DashboardEvent(
      itemType: 'EVENT',
      title: 'День открытых дверей',
      subtype: 'COLLEGE',
      startsAt: DateTime(2026, 12, 20, 10),
    ),
  ],
  monthProgress: const DashboardProgress(month: '2026-12', done: 3, total: 4),
  highRiskTasks: 2,
);

void main() {
  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);

  /// Phone of 360×740 logical px: any overflow fails the test.
  Future<void> pumpScreen(WidgetTester tester, DashboardApi api) async {
    tester.view.devicePixelRatio = 2;
    tester.view.physicalSize = const Size(720, 1480);
    addTearDown(tester.view.reset);
    final container = ProviderContainer.test(
      overrides: [dashboardApiProvider.overrideWithValue(api)],
    );
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          home: const DashboardScreen(),
        ),
      ),
    );
    await tester.pump();
  }

  Future<void> scrollTo(WidgetTester tester, Finder finder) =>
      tester.scrollUntilVisible(
        finder,
        200,
        scrollable: find
            .descendant(
              of: find.byType(ListView),
              matching: find.byType(Scrollable),
            )
            .first,
      );

  testWidgets('should_show_skeleton_when_dashboard_is_loading', (
    tester,
  ) async {
    await pumpScreen(tester, FakeDashboardApi(Completer<Dashboard>()));

    expect(find.byType(Skeleton), findsWidgets);
    expect(find.byType(MyTasksCard), findsNothing);
  });

  testWidgets('should_show_error_and_reload_when_retry_is_pressed', (
    tester,
  ) async {
    final api = FakeDashboardApi(
      const ApiException(message: 'Сервер не отвечает'),
    );
    await pumpScreen(tester, api);

    expect(find.text('Сервер не отвечает'), findsOneWidget);

    api.result = _student;
    await tester.tap(find.text('Повторить'));
    await tester.pump();
    await tester.pump();

    expect(api.calls, 2);
    expect(find.text('Привет, Бегайым!'), findsOneWidget);
  });

  testWidgets('should_show_student_blocks_without_overflow_when_loaded', (
    tester,
  ) async {
    await pumpScreen(tester, FakeDashboardApi(_student));

    expect(find.text('Привет, Бегайым!'), findsOneWidget);
    expect(find.text('Расписание на сегодня'), findsOneWidget);
    expect(find.text('10:00 – 11:30'), findsOneWidget);

    await scrollTo(tester, find.byType(MyTasksCard));
    expect(find.text('От: Кылычбекова Гузель Асановна'), findsOneWidget);
    expect(find.text('В процессе'), findsOneWidget);

    await scrollTo(tester, find.text('Ближайшие события'));
    expect(find.text('Событие колледжа'), findsOneWidget);

    await scrollTo(tester, find.text('Мой прогресс'));
    expect(find.text('75%'), findsOneWidget);
    expect(find.text('3 из 4 задач выполнено в этом месяце'), findsOneWidget);

    await scrollTo(tester, find.text('Начать чат'));
    expect(
      find.text('2 задачи с высоким риском не успеть к сроку'),
      findsOneWidget,
    );
    expect(tester.takeException(), isNull);
  });

  testWidgets('should_show_empty_blocks_when_student_has_nothing_today', (
    tester,
  ) async {
    await pumpScreen(
      tester,
      FakeDashboardApi(
        const Dashboard(
          fullName: 'Даудбек',
          role: 'STUDENT',
          sections: {'SCHEDULE', 'MY_TASKS'},
        ),
      ),
    );

    expect(find.text('Сегодня занятий нет'), findsOneWidget);
    await scrollTo(tester, find.text('Задач нет'));
    expect(find.text('Задач нет'), findsOneWidget);
    // No risks section → the banner offers help instead of a warning.
    await scrollTo(tester, find.text('Начать чат'));
    expect(
      find.text('Подобрать материалы · Составить план · Найти идеи'),
      findsOneWidget,
    );
  });

  testWidgets('should_show_teacher_blocks_and_no_assistant_when_teacher', (
    tester,
  ) async {
    await pumpScreen(
      tester,
      FakeDashboardApi(
        const Dashboard(
          fullName: 'Айдар Асакеев',
          role: 'TEACHER',
          sections: {'SCHEDULE', 'AUTHORED_TASKS'},
          authoredTasks: [
            DashboardAuthoredTask(
              taskId: 1,
              title: 'Лабораторная 3',
              assigned: 5,
              done: 17,
            ),
          ],
        ),
      ),
    );

    await scrollTo(tester, find.text('Задачи группам'));
    // Mock-up bug «17 из 5» is fixed.
    expect(find.text('5 из 5'), findsOneWidget);
    expect(find.byType(MyTasksCard), findsNothing);
    expect(find.byType(AssistantBanner), findsNothing);
  });
}
