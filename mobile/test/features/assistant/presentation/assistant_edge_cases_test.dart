import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/assistant/application/assistant_providers.dart';
import 'package:flow_mobile/features/assistant/data/assistant_api.dart';
import 'package:flow_mobile/features/assistant/data/models/assistant_command.dart';
import 'package:flow_mobile/features/assistant/data/models/risk.dart';
import 'package:flow_mobile/features/assistant/data/models/study_plan.dart';
import 'package:flow_mobile/features/assistant/presentation/assistant_screen.dart';
import 'package:flow_mobile/features/assistant/presentation/widgets/commands_card.dart';
import 'package:flow_mobile/features/assistant/presentation/widgets/fresh_state_view.dart';
import 'package:flow_mobile/features/assistant/presentation/widgets/plan_card.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_assistant_api.dart';

final _plan = StudyPlan(
  mode: PlanMode.highestRisk,
  days: [
    PlannedDay(
      day: DateTime(2030, 1, 2),
      entries: const [
        PlanEntry(
          assignmentId: 1,
          taskId: 1,
          title: 'Диплом',
          fitsBeforeDeadline: true,
        ),
      ],
    ),
  ],
  unplanned: const [],
);

final _risk = Risk(
  assignmentId: 1,
  taskId: 1,
  title: 'Курсовая',
  probability: 0.83,
  level: RiskLevel.high,
  deadline: DateTime.utc(2030, 1, 1, 10),
);

const _command = AssistantCommand(id: 'show-risks', title: 'Где я рискую');

/// Audit cases: stale plan, errors behind old data, double taps, replies.
void main() {
  late FakeAssistantApi api;

  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);

  setUp(() => api = FakeAssistantApi());

  /// Phone of 360×740 logical px: any overflow fails the test.
  Future<void> pumpScreen(WidgetTester tester) async {
    tester.view.devicePixelRatio = 2;
    tester.view.physicalSize = const Size(720, 1480);
    addTearDown(tester.view.reset);
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: ProviderContainer.test(
          overrides: [assistantApiProvider.overrideWithValue(api)],
        ),
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          home: const AssistantScreen(),
        ),
      ),
    );
    await tester.pump();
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

  Finder inPlanCard(Finder matching) =>
      find.descendant(of: find.byType(PlanCard), matching: matching);

  group('PlanCard', () {
    testWidgets('should_show_skeleton_not_old_plan_when_params_change', (
      tester,
    ) async {
      api.planResult = _plan;
      await pumpScreen(tester);
      await scrollTo(tester, find.text('Диплом'));

      final pending = Completer<StudyPlan>();
      api.planResult = pending;
      await tester.tap(find.byKey(PlanCard.daysKey(14)));
      await tester.pump();

      expect(find.text('Диплом'), findsNothing);
      expect(inPlanCard(find.byType(Skeleton)), findsWidgets);
      expect(api.planCalls.last.days, 14);

      pending.complete(_plan);
      await tester.pump();
      await tester.pump();
      expect(find.text('Диплом'), findsOneWidget);
    });

    testWidgets('should_show_error_not_old_plan_when_reload_fails', (
      tester,
    ) async {
      api.planResult = _plan;
      await pumpScreen(tester);
      final byDeadline = find.byKey(
        PlanCard.modeKey(PlanMode.earliestDeadline),
      );
      await scrollTo(tester, byDeadline);

      api.planResult = const ApiException(message: 'План недоступен');
      await tester.tap(byDeadline);
      await tester.pump();
      await tester.pump();

      expect(find.text('План недоступен'), findsOneWidget);
      expect(find.text('Диплом'), findsNothing);

      api.planResult = _plan;
      await tester.tap(inPlanCard(find.text('Повторить')));
      await tester.pump();
      await tester.pump();
      expect(find.text('План недоступен'), findsNothing);
      expect(find.text('Диплом'), findsOneWidget);
      expect(api.planCalls.last.mode, PlanMode.earliestDeadline);
    });

    testWidgets('should_show_error_when_first_plan_load_fails', (tester) async {
      api.planResult = const ApiException(message: 'План недоступен');
      await pumpScreen(tester);
      await scrollTo(tester, find.text('План недоступен'));

      expect(inPlanCard(find.text('Повторить')), findsOneWidget);
    });
  });

  testWidgets('should_show_error_not_old_risks_when_refresh_fails', (
    tester,
  ) async {
    api.risksResult = [_risk];
    await pumpScreen(tester);
    expect(find.text('83%'), findsOneWidget);

    api.risksResult = const ApiException(message: 'Сервер не отвечает');
    await tester.fling(find.byType(ListView), const Offset(0, 400), 1000);
    await tester.pumpAndSettle();

    expect(find.text('Сервер не отвечает'), findsOneWidget);
    expect(find.text('83%'), findsNothing);
  });

  testWidgets('should_show_progress_bar_with_risks_while_refreshing', (
    tester,
  ) async {
    api.risksResult = [_risk];
    await pumpScreen(tester);

    final pending = Completer<List<Risk>>();
    api.risksResult = pending;
    await tester.fling(find.byType(ListView), const Offset(0, 400), 1000);
    await tester.pump();
    await tester.pump(const Duration(seconds: 1));

    expect(find.byKey(FreshStateView.refreshingKey), findsWidgets);
    expect(find.text('83%'), findsOneWidget);

    pending.complete([_risk]);
    await tester.pumpAndSettle();
    expect(find.byKey(FreshStateView.refreshingKey), findsNothing);
  });

  group('commands', () {
    testWidgets('should_execute_once_when_command_is_tapped_twice', (
      tester,
    ) async {
      final reply = Completer<AssistantReply>();
      api
        ..actionsResult = [_command]
        ..executeResult = reply;
      await pumpScreen(tester);

      final button = find.byKey(CommandsCard.commandKey(_command.id));
      await scrollTo(tester, button);
      await tester.tap(button);
      await tester.pump();
      await tester.tap(button, warnIfMissed: false);
      await tester.pump();

      reply.complete(
        const AssistantReply(actionId: 'show-risks', message: 'Готово'),
      );
      await tester.pump();
      await tester.pump();

      expect(api.executeCalls, hasLength(1));
    });

    test('should_ignore_second_run_while_first_is_in_flight', () async {
      final reply = Completer<AssistantReply>();
      api.executeResult = reply;
      final container = ProviderContainer.test(
        overrides: [assistantApiProvider.overrideWithValue(api)],
      );
      container.listen(assistantCommandProvider, (_, _) {});
      final notifier = container.read(assistantCommandProvider.notifier);

      final first = notifier.run(_command);
      final second = notifier.run(_command);
      reply.complete(
        const AssistantReply(actionId: 'show-risks', message: 'Готово'),
      );
      await Future.wait([first, second]);

      expect(api.executeCalls, hasLength(1));
      expect(container.read(assistantCommandProvider).reply?.message, 'Готово');
    });

    testWidgets('should_keep_previous_reply_when_next_command_fails', (
      tester,
    ) async {
      api
        ..actionsResult = [_command]
        ..executeResult = const AssistantReply(
          actionId: 'show-risks',
          message: 'Задач с высоким риском: 1 из 2',
        );
      await pumpScreen(tester);

      final button = find.byKey(CommandsCard.commandKey(_command.id));
      await scrollTo(tester, button);
      await tester.tap(button);
      await tester.pump();
      await tester.pump();

      api.executeResult = const ApiException(message: 'Нет соединения');
      await tester.ensureVisible(button);
      await tester.tap(button);
      await tester.pump();
      await tester.pump();

      await scrollTo(tester, find.byKey(CommandsCard.replyKey));
      expect(find.byKey(CommandsCard.errorKey), findsOneWidget);
      expect(find.text('Нет соединения'), findsOneWidget);
      expect(find.text('Задач с высоким риском: 1 из 2'), findsOneWidget);
    });
  });
}
