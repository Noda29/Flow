import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/tasks/application/task_external_actions.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/submission_view.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

const _url = 'https://github.com/flow-demo/sql-window-functions';

class _FakeActions extends TaskExternalActions {
  _FakeActions({this.canOpen = true});

  final bool canOpen;
  final opened = <Uri>[];

  @override
  Future<bool> openLink(Uri uri) async {
    opened.add(uri);
    return canOpen;
  }
}

Future<void> _pump(WidgetTester tester, _FakeActions actions) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  await tester.pumpWidget(
    ProviderScope(
      overrides: [taskExternalActionsProvider.overrideWithValue(actions)],
      child: MaterialApp(
        theme: AppTheme.light(useGoogleFonts: false),
        home: const Scaffold(body: SubmissionView(link: _url)),
      ),
    ),
  );
}

void main() {
  testWidgets('should_open_browser_when_link_tapped', (tester) async {
    final a = _FakeActions();
    await _pump(tester, a);
    expect(find.byType(SelectableText), findsNothing);

    await tester.tap(find.byKey(SubmissionView.openLinkTap));
    await tester.pump();

    expect(a.opened.single.toString(), _url);
  });

  testWidgets('should_copy_and_show_snackbar_when_link_cannot_be_opened', (
    tester,
  ) async {
    final copied = <String>[];
    tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(
      SystemChannels.platform,
      (call) async {
        if (call.method == 'Clipboard.setData') {
          copied.add((call.arguments as Map)['text'] as String);
        }
        return null;
      },
    );
    addTearDown(
      () => tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(
        SystemChannels.platform,
        null,
      ),
    );
    await _pump(tester, _FakeActions(canOpen: false));

    await tester.tap(find.byKey(SubmissionView.openLinkTap));
    await tester.pump();
    await tester.pump();

    expect(copied, [_url]);
    expect(find.textContaining('скопирована'), findsOneWidget);
  });

  testWidgets('should_copy_without_opening_when_copy_button_tapped', (
    tester,
  ) async {
    final copied = <String>[];
    tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(
      SystemChannels.platform,
      (call) async {
        if (call.method == 'Clipboard.setData') {
          copied.add((call.arguments as Map)['text'] as String);
        }
        return null;
      },
    );
    addTearDown(
      () => tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(
        SystemChannels.platform,
        null,
      ),
    );
    final a = _FakeActions();
    await _pump(tester, a);

    await tester.tap(find.byKey(SubmissionView.copyLinkButton));
    await tester.pump();
    await tester.pump();

    expect(copied, [_url]);
    expect(a.opened, isEmpty);
    expect(find.text('Ссылка скопирована'), findsOneWidget);
  });
}
