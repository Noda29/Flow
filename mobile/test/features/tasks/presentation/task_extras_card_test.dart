import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/tasks/application/task_external_actions.dart';
import 'package:flow_mobile/features/tasks/data/models/task_details.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/task_extras_card.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

class _FakeActions extends TaskExternalActions {
  _FakeActions({this.canOpen = true});

  final bool canOpen;
  final opened = <Uri>[];
  final copied = <Uri>[];
  final shared = <String>[];

  @override
  Future<bool> openLink(Uri uri) async {
    opened.add(uri);
    return canOpen;
  }

  @override
  Future<void> copyLink(Uri uri) async => copied.add(uri);

  @override
  Future<void> shareIcs(String content, {required String subject}) async =>
      shared.add(content);
}

Future<void> _pump(
  WidgetTester tester,
  _FakeActions actions,
  TaskDetails task,
) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  await tester.pumpWidget(
    ProviderScope(
      overrides: [taskExternalActionsProvider.overrideWithValue(actions)],
      child: MaterialApp(
        theme: AppTheme.light(useGoogleFonts: false),
        home: Scaffold(
          body: TaskExtrasCard(task: task, clock: () => DateTime.utc(2026)),
        ),
      ),
    ),
  );
}

void main() {
  final task = TaskDetails(
    taskId: 3,
    title: 'Отчёт',
    description: 'Сдать в https://drive.example.com/very/long/path/for/report',
    deadline: DateTime.utc(2026, 12, 25),
  );

  testWidgets('should_open_link_when_button_tapped', (tester) async {
    final a = _FakeActions();
    await _pump(tester, a, task);
    await tester.tap(find.byKey(TaskExtrasCard.linkKey(0)));
    await tester.pump();
    expect(a.opened.single.host, 'drive.example.com');
    expect(a.copied, isEmpty);
  });

  testWidgets('should_copy_link_when_it_cannot_be_opened', (tester) async {
    final a = _FakeActions(canOpen: false);
    await _pump(tester, a, task);
    await tester.tap(find.byKey(TaskExtrasCard.linkKey(0)));
    await tester.pump();
    await tester.pump();
    expect(a.copied, hasLength(1));
    expect(find.textContaining('скопирована'), findsOneWidget);
  });

  testWidgets('should_share_ics_when_export_tapped', (tester) async {
    final a = _FakeActions();
    await _pump(tester, a, task);
    await tester.tap(find.byKey(TaskExtrasCard.exportKey));
    await tester.pump();
    expect(a.shared.single, contains('UID:task-deadline-3@flow'));
  });

  testWidgets('should_show_nothing_when_no_link_and_no_deadline', (
    tester,
  ) async {
    await _pump(
      tester,
      _FakeActions(),
      const TaskDetails(taskId: 1, title: 't'),
    );
    expect(find.byType(OutlinedButton), findsNothing);
  });
}
