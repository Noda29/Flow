import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/core/router/app_routes.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/assistant/application/assistant_providers.dart';
import 'package:flow_mobile/features/assistant/data/assistant_api.dart';
import 'package:flow_mobile/features/assistant/data/models/risk.dart';
import 'package:flow_mobile/features/assistant/data/models/risk_radar.dart';
import 'package:flow_mobile/features/assistant/presentation/assistant_screen.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_assistant_api.dart';

const _radar = RiskRadar(
  summary: RadarSummary(
    totalStudents: 3,
    criticalCount: 1,
    attentionCount: 1,
    okCount: 1,
  ),
  students: [
    RadarStudent(
      studentId: 11,
      fullName: 'Бекболот Асанов с очень длинной фамилией для проверки',
      email: 'bekbolot.asanov.very.long@flow.kg',
      groupCode: 'D-23-2',
      highRiskTasksCount: 2,
      maxRiskProbability: 0.91,
      attendancePercent: 55,
      tuitionDebt: 1250000,
      status: RadarStatus.critical,
      factors: [
        '2 задачи с высоким риском',
        'Посещаемость 55%',
        'Долг 1 250 000 KGS',
      ],
    ),
    RadarStudent(
      studentId: 12,
      fullName: 'Анна Ким',
      email: 'anna@flow.kg',
      groupCode: 'D-23-2',
      maxRiskProbability: 0.7,
      status: RadarStatus.attention,
      factors: ['1 задача с высоким риском'],
    ),
    RadarStudent(
      studentId: 13,
      fullName: 'Вика Ли',
      email: 'vika@flow.kg',
      status: RadarStatus.ok,
    ),
  ],
);

void main() {
  late FakeAssistantApi api;

  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);

  setUp(() => api = FakeAssistantApi());

  /// Phone of 360×740 logical px: any overflow fails the test. The router
  /// has the assistant and a stand-in for «Сообщество».
  Future<void> pumpScreen(WidgetTester tester, UserRole role) async {
    tester.view.devicePixelRatio = 2;
    tester.view.physicalSize = const Size(720, 1480);
    addTearDown(tester.view.reset);
    final router = GoRouter(
      initialLocation: AppRoutes.assistant,
      routes: [
        GoRoute(
          path: AppRoutes.assistant,
          builder: (context, state) => const AssistantScreen(),
        ),
        GoRoute(
          path: AppRoutes.community,
          builder: (context, state) =>
              const Scaffold(body: Text('Экран сообщества')),
        ),
      ],
    );
    addTearDown(router.dispose);
    final container = ProviderContainer.test(
      overrides: [
        assistantApiProvider.overrideWithValue(api),
        assistantRoleProvider.overrideWithValue(role),
      ],
    );
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp.router(
          theme: AppTheme.light(useGoogleFonts: false),
          routerConfig: router,
        ),
      ),
    );
    await tester.pump();
  }

  testWidgets('should_show_radar_instead_of_student_cards_when_curator', (
    tester,
  ) async {
    api.radarResult = _radar;
    await pumpScreen(tester, UserRole.curator);
    await tester.pump();

    expect(find.text('Радар рисков'), findsOneWidget);
    expect(find.text('Риск срыва дедлайнов'), findsNothing);
    expect(api.riskCalls, 0);
    expect(find.textContaining('Бекболот'), findsOneWidget);
    expect(find.text('91%'), findsOneWidget);
    expect(find.text('55%'), findsOneWidget);
    expect(find.text('2 задачи с высоким риском'), findsOneWidget);
    expect(find.byKey(const ValueKey('radar.filter.CRITICAL')), findsOneWidget);
  });

  testWidgets('should_keep_only_chosen_status_when_filter_tapped', (
    tester,
  ) async {
    api.radarResult = _radar;
    await pumpScreen(tester, UserRole.admin);
    await tester.pump();

    await tester.tap(find.byKey(const ValueKey('radar.filter.ATTENTION')));
    await tester.pump();

    expect(find.text('Анна Ким'), findsOneWidget);
    expect(find.textContaining('Бекболот'), findsNothing);
    expect(find.text('Вика Ли'), findsNothing);

    await tester.tap(find.byKey(const ValueKey('radar.filter.ATTENTION')));
    await tester.pump();
    expect(find.textContaining('Бекболот'), findsOneWidget);
  });

  testWidgets('should_show_empty_and_error_states_when_radar_has_no_data', (
    tester,
  ) async {
    api.radarResult = const RiskRadar();
    await pumpScreen(tester, UserRole.curator);
    await tester.pump();
    expect(find.text('Студентов нет'), findsOneWidget);
  });

  testWidgets('should_show_error_with_retry_when_radar_fails', (tester) async {
    api.radarResult = const ApiException(message: 'Сервер не отвечает');
    await pumpScreen(tester, UserRole.curator);
    await tester.pump();
    expect(find.text('Сервер не отвечает'), findsOneWidget);

    api.radarResult = _radar;
    await tester.tap(find.text('Повторить'));
    await tester.pump();
    await tester.pump();
    expect(api.radarCalls, hasLength(2));
    expect(find.text('Анна Ким'), findsOneWidget);
  });

  testWidgets('should_show_skeleton_when_radar_is_loading', (tester) async {
    api.radarResult = Completer<RiskRadar>();
    await pumpScreen(tester, UserRole.curator);

    expect(find.byType(Skeleton), findsWidgets);
  });

  testWidgets('should_open_direct_chat_and_go_to_community_when_write_tapped', (
    tester,
  ) async {
    api.radarResult = _radar;
    await pumpScreen(tester, UserRole.curator);
    await tester.pump();

    await tester.tap(find.text('Написать в чат').first);
    await tester.pump();
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 500));

    expect(api.openChatCalls, [11]);
    expect(find.text('Экран сообщества'), findsOneWidget);
  });

  testWidgets('should_show_snack_bar_when_direct_chat_fails', (tester) async {
    api
      ..radarResult = _radar
      ..openChatResult = const ApiException(message: 'Нет связи');
    await pumpScreen(tester, UserRole.curator);
    await tester.pump();

    await tester.tap(find.text('Написать в чат').first);
    await tester.pump();
    await tester.pump();

    expect(find.text('Нет связи'), findsOneWidget);
    expect(find.text('Экран сообщества'), findsNothing);
  });

  testWidgets('should_show_error_not_stale_data_when_pull_to_refresh_fails', (
    tester,
  ) async {
    api.radarResult = _radar;
    await pumpScreen(tester, UserRole.curator);
    await tester.pump();
    expect(find.text('Анна Ким'), findsOneWidget);

    api.radarResult = const ApiException(message: 'Обновление не удалось');
    await tester.fling(find.byType(ListView), const Offset(0, 400), 1000);
    await tester.pump();
    await tester.pump(const Duration(seconds: 1));
    await tester.pump();

    expect(find.text('Обновление не удалось'), findsOneWidget);
    expect(find.text('Повторить'), findsOneWidget);
    expect(find.text('Анна Ким'), findsNothing);
  });

  testWidgets('should_block_double_and_parallel_taps_when_opening_chat', (
    tester,
  ) async {
    final pending = Completer<int>();
    api
      ..radarResult = _radar
      ..openChatResult = pending;
    await pumpScreen(tester, UserRole.curator);
    await tester.pump();

    final buttons = find.text('Написать в чат');
    await tester.tap(buttons.at(0));
    await tester.pump();
    // Second tap on the same card and tap on another card must both be ignored.
    await tester.tap(buttons.at(0));
    await tester.tap(buttons.at(1));
    await tester.pump();

    expect(api.openChatCalls, [11]);

    pending.complete(5);
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 500));

    expect(api.openChatCalls, [11]);
    expect(find.text('Экран сообщества'), findsOneWidget);
  });

  testWidgets('should_show_reason_chips_when_student_sees_risks', (
    tester,
  ) async {
    api.risksResult = const [
      Risk(
        assignmentId: 1,
        taskId: 1,
        title: 'Курсовая',
        probability: 0.9,
        level: RiskLevel.high,
        reasons: [
          'До дедлайна менее 24 ч',
          'Плотное расписание: 8 пар до дедлайна и ещё очень длинный хвост',
        ],
      ),
    ];
    await pumpScreen(tester, UserRole.student);
    await tester.pump();

    expect(find.text('Радар рисков'), findsNothing);
    expect(find.text('До дедлайна менее 24 ч'), findsOneWidget);
    expect(find.textContaining('Плотное расписание'), findsOneWidget);
    expect(api.radarCalls, isEmpty);
  });
}
