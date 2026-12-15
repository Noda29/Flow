import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/assistant/data/assistant_api.dart';
import 'package:flow_mobile/features/assistant/data/models/assistant_command.dart';
import 'package:flow_mobile/features/assistant/data/models/risk.dart';
import 'package:flow_mobile/features/assistant/data/models/study_plan.dart';
import 'package:flow_mobile/features/assistant/presentation/assistant_screen.dart';
import 'package:flow_mobile/features/assistant/presentation/widgets/commands_card.dart';
import 'package:flow_mobile/features/assistant/presentation/widgets/plan_card.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

/// AssistantApi without HTTP. Each `*Result` is a value, an error to throw,
/// or a [Completer] whose future is returned (to keep the card loading).
class FakeAssistantApi implements AssistantApi {
  Object risksResult = const <Risk>[];
  Object planResult = _emptyPlan;
  Object actionsResult = const <AssistantCommand>[];
  Object executeResult = const AssistantReply(actionId: '', message: '');

  int riskCalls = 0;
  final List<PlanParams> planCalls = [];
  final List<(String, Map<String, String>)> executeCalls = [];

  static const StudyPlan _emptyPlan = StudyPlan(
    mode: PlanMode.highestRisk,
    days: [],
    unplanned: [],
  );

  Future<T> _answer<T>(Object result) {
    if (result is Completer<T>) return result.future;
    if (result is T) return Future<T>.value(result as T);
    return Future<T>.error(result);
  }

  @override
  Future<List<Risk>> risks() {
    riskCalls++;
    return _answer(risksResult);
  }

  @override
  Future<StudyPlan> plan(PlanParams params) {
    planCalls.add(params);
    return _answer(planResult);
  }

  @override
  Future<List<AssistantCommand>> actions() => _answer(actionsResult);

  @override
  Future<AssistantReply> execute(
    String actionId, {
    Map<String, String> params = const {},
  }) {
    executeCalls.add((actionId, params));
    return _answer(executeResult);
  }
}

final _risk = Risk(
  assignmentId: 1,
  taskId: 1,
  title: 'Курсовая работа по базам данных с очень длинным названием',
  probability: 0.83,
  level: RiskLevel.high,
  deadline: DateTime.utc(2030, 1, 1, 10),
  scorer: RiskScorer.onnx,
  scoredAt: DateTime.utc(2029, 12, 30, 8),
);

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
          risk: RiskLevel.high,
          fitsBeforeDeadline: false,
        ),
      ],
    ),
  ],
  unplanned: const [
    PlanEntry(
      assignmentId: 2,
      taskId: 2,
      title: 'Реферат',
      fitsBeforeDeadline: true,
    ),
  ],
);

const _recalculate = AssistantCommand(
  id: 'recalculate-risks',
  title: 'Обновить оценку рисков',
  description: 'Пересчитывает риск по всем открытым задачам',
);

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
    final container = ProviderContainer.test(
      overrides: [assistantApiProvider.overrideWithValue(api)],
    );
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          home: const AssistantScreen(),
        ),
      ),
    );
    await tester.pump();
  }

  Finder listScrollable() => find
      .descendant(of: find.byType(ListView), matching: find.byType(Scrollable))
      .first;

  Future<void> scrollTo(WidgetTester tester, Finder finder) =>
      tester.scrollUntilVisible(finder, 200, scrollable: listScrollable());

  testWidgets('should_show_skeletons_when_data_is_loading', (tester) async {
    api
      ..risksResult = Completer<List<Risk>>()
      ..planResult = Completer<StudyPlan>()
      ..actionsResult = Completer<List<AssistantCommand>>();

    await pumpScreen(tester);

    expect(find.text('Риск срыва дедлайнов'), findsOneWidget);
    expect(find.byType(Skeleton), findsWidgets);
    expect(find.text('Курсовая'), findsNothing);
  });

  testWidgets('should_show_error_and_retry_when_risks_fail_to_load', (
    tester,
  ) async {
    api.risksResult = const ApiException(message: 'Сервер не отвечает');
    await pumpScreen(tester);

    expect(find.text('Сервер не отвечает'), findsOneWidget);

    api.risksResult = [_risk];
    await tester.tap(find.text('Повторить'));
    await tester.pump();
    await tester.pump();

    expect(api.riskCalls, 2);
    expect(find.text('Сервер не отвечает'), findsNothing);
    expect(find.text('83%'), findsOneWidget);
  });

  testWidgets('should_show_empty_states_when_student_has_no_open_tasks', (
    tester,
  ) async {
    await pumpScreen(tester);

    expect(find.text('Открытых задач нет'), findsOneWidget);
    await scrollTo(tester, find.text('Планировать нечего'));
    expect(find.text('Планировать нечего'), findsOneWidget);
    await scrollTo(tester, find.text('Команд пока нет'));
    expect(find.text('Команд пока нет'), findsOneWidget);
  });

  testWidgets('should_show_probability_level_and_plan_when_data_is_loaded', (
    tester,
  ) async {
    api
      ..risksResult = [_risk]
      ..planResult = _plan;
    await pumpScreen(tester);

    expect(find.textContaining('Курсовая работа'), findsOneWidget);
    expect(find.text('83%'), findsOneWidget);
    expect(find.text('Высокий риск'), findsNWidgets(2));
    expect(find.textContaining('Срок: 1 янв'), findsOneWidget);
    expect(find.textContaining('Оценка: ML-модель'), findsOneWidget);

    await scrollTo(tester, find.text('Реферат'));
    expect(find.text('Диплом'), findsOneWidget);
    expect(find.text('Не успеть до срока'), findsOneWidget);
    expect(find.text('Не поместилось в план'), findsOneWidget);
    expect(find.textContaining('2 января'), findsOneWidget);
  });

  testWidgets('should_reload_plan_when_mode_or_days_are_changed', (
    tester,
  ) async {
    await pumpScreen(tester);
    expect(api.planCalls.last, const PlanParams());

    final byDeadline = find.byKey(PlanCard.modeKey(PlanMode.earliestDeadline));
    await scrollTo(tester, byDeadline);
    await tester.tap(byDeadline);
    await tester.pump();
    expect(api.planCalls.last.mode, PlanMode.earliestDeadline);

    await tester.tap(find.byKey(PlanCard.daysKey(14)));
    await tester.pump();
    await tester.tap(find.byKey(PlanCard.perDayKey(3)));
    await tester.pump();

    expect(
      api.planCalls.last,
      const PlanParams(mode: PlanMode.earliestDeadline, days: 14, perDay: 3),
    );
  });

  testWidgets('should_run_command_show_reply_and_reload_risks_when_tapped', (
    tester,
  ) async {
    final reply = Completer<AssistantReply>();
    api
      ..actionsResult = [_recalculate]
      ..executeResult = reply;
    await pumpScreen(tester);
    expect(api.riskCalls, 1);

    final button = find.byKey(CommandsCard.commandKey(_recalculate.id));
    await scrollTo(tester, button);
    await tester.tap(button);
    await tester.pump();

    // Spinner inside the button while the command runs.
    expect(
      find.descendant(
        of: button,
        matching: find.byType(CircularProgressIndicator),
      ),
      findsOneWidget,
    );

    reply.complete(
      const AssistantReply(
        actionId: 'recalculate-risks',
        message: 'Оценка обновлена, задач: 2',
        items: [ReplyItem(title: 'Курсовая', detail: 'Срок', tag: 'HIGH')],
      ),
    );
    await tester.pump();
    await tester.pump();

    expect(api.executeCalls.single.$1, 'recalculate-risks');
    expect(api.executeCalls.single.$2, {
      'mode': 'HIGHEST_RISK',
      'days': '7',
      'perDay': '2',
    });
    await scrollTo(tester, find.byKey(CommandsCard.replyKey));
    expect(find.text('Оценка обновлена, задач: 2'), findsOneWidget);
    expect(api.riskCalls, 2);
  });

  testWidgets('should_show_error_when_command_fails', (tester) async {
    api
      ..actionsResult = [_recalculate]
      ..executeResult = const ApiException(message: 'Недостаточно прав');
    await pumpScreen(tester);

    final button = find.byKey(CommandsCard.commandKey(_recalculate.id));
    await scrollTo(tester, button);
    await tester.tap(button);
    await tester.pump();
    await tester.pump();

    await scrollTo(tester, find.text('Недостаточно прав'));
    expect(find.text('Недостаточно прав'), findsOneWidget);
    expect(find.byKey(CommandsCard.replyKey), findsNothing);
  });

  testWidgets('should_reload_data_when_pulled_to_refresh', (tester) async {
    api.risksResult = [_risk];
    await pumpScreen(tester);
    expect(api.riskCalls, 1);

    await tester.fling(find.byType(ListView), const Offset(0, 400), 1000);
    await tester.pumpAndSettle();

    expect(api.riskCalls, 2);
    expect(api.planCalls, hasLength(2));
  });
}
