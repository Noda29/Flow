import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/auth/auth_state.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/core/router/app_routes.dart';
import 'package:flow_mobile/core/router/app_shell.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

class _SignedIn extends AuthNotifier {
  @override
  AuthState build() => const Authenticated(
    User(
      id: 1,
      email: 'u@flow.local',
      fullName: 'Тест',
      role: UserRole.student,
    ),
  );
}

const _showMessage = Key('screen.message');
const _newItem = Key('screen.new');

/// A tab screen built the way the features build theirs (its own Scaffold
/// with a button at the bottom), inside the real [AppShell].
Future<void> _pumpScreenInShell(WidgetTester tester) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  final router = GoRouter(
    initialLocation: AppRoutes.tasks,
    routes: [
      ShellRoute(
        builder: (context, state, child) =>
            AppShell(location: state.matchedLocation, child: child),
        routes: [
          GoRoute(
            path: AppRoutes.tasks,
            pageBuilder: (context, state) => NoTransitionPage<void>(
              child: Scaffold(
                body: Center(
                  child: Builder(
                    builder: (context) => TextButton(
                      key: _showMessage,
                      onPressed: () => ScaffoldMessenger.of(
                        context,
                      ).showSnackBar(const SnackBar(content: Text('Готово'))),
                      child: const Text('Показать сообщение'),
                    ),
                  ),
                ),
                floatingActionButton: FloatingActionButton.extended(
                  key: _newItem,
                  onPressed: () {},
                  label: const Text('Создать'),
                ),
              ),
            ),
          ),
        ],
      ),
    ],
  );
  addTearDown(router.dispose);
  final container = ProviderContainer.test(
    overrides: [authProvider.overrideWith(_SignedIn.new)],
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

void main() {
  group('messages', () {
    testWidgets(
      'should_show_a_snack_bar_above_the_screen_button_when_the_screen_is_in_the_shell',
      (tester) async {
        await _pumpScreenInShell(tester);

        await tester.tap(find.byKey(_showMessage));
        await tester.pump();
        // The SnackBar slides in; the screen's button moves up over it.
        await tester.pump(const Duration(seconds: 1));

        expect(find.text('Готово'), findsOneWidget);
        final snackBar = tester.getRect(find.byType(SnackBar));
        expect(
          snackBar.overlaps(tester.getRect(find.byKey(_newItem))),
          isFalse,
        );
        expect(
          snackBar.bottom,
          lessThanOrEqualTo(tester.getRect(find.byType(NavigationBar)).top),
        );
      },
    );
  });
}
