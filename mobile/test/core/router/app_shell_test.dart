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
  _SignedIn(this.role);

  final UserRole role;

  @override
  AuthState build() => Authenticated(
    User(id: 1, email: 'u@flow.local', fullName: 'Тест', role: role),
  );
}

const _showMessage = Key('screen.message');
const _newItem = Key('screen.new');
const _openNotes = Key('more.notes');

/// How many times each tab screen was created, by its title.
final Map<String, int> _created = {};

/// A tab screen with its own state: a counter that a tap increases.
class _TabScreen extends StatefulWidget {
  const _TabScreen(this.title);

  final String title;

  @override
  State<_TabScreen> createState() => _TabScreenState();
}

class _TabScreenState extends State<_TabScreen> {
  int _taps = 0;

  @override
  void initState() {
    super.initState();
    _created.update(widget.title, (n) => n + 1, ifAbsent: () => 1);
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    body: Center(
      child: TextButton(
        key: ValueKey('tap.${widget.title}'),
        onPressed: () => setState(() => _taps++),
        child: Text('${widget.title}: $_taps'),
      ),
    ),
  );
}

/// The Tasks tab built the way the features build theirs: its own Scaffold
/// with a button at the bottom.
class _TasksScreen extends StatelessWidget {
  const _TasksScreen();

  @override
  Widget build(BuildContext context) => Scaffold(
    body: Center(
      child: Builder(
        builder: (context) => TextButton(
          key: _showMessage,
          onPressed: () =>
              ScaffoldMessenger.of(context)
                  .showSnackBar(const SnackBar(content: Text('Готово'))),
          child: const Text('Показать сообщение'),
        ),
      ),
    ),
    floatingActionButton: FloatingActionButton.extended(
      key: _newItem,
      onPressed: () {},
      label: const Text('Создать'),
    ),
  );
}

/// The «Ещё» tab: a list that opens a screen nested under it.
class _MoreScreen extends StatelessWidget {
  const _MoreScreen();

  @override
  Widget build(BuildContext context) => Scaffold(
    body: Center(
      child: TextButton(
        key: _openNotes,
        onPressed: () => context.push(AppRoutes.notes),
        child: const Text('Список «Ещё»'),
      ),
    ),
  );
}

StatefulShellBranch _branch(String path, Widget screen, [List<GoRoute>? sub]) =>
    StatefulShellBranch(
      routes: [
        GoRoute(
          path: path,
          builder: (context, state) => screen,
          routes: sub ?? const [],
        ),
      ],
    );

/// The real [tabsRoute] with a stub screen in every tab.
Future<void> _pumpShell(
  WidgetTester tester, {
  UserRole role = UserRole.student,
  String initialLocation = AppRoutes.dashboard,
}) async {
  _created.clear();
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  final router = GoRouter(
    initialLocation: initialLocation,
    routes: [
      tabsRoute(
        branches: [
          _branch(AppRoutes.dashboard, const _TabScreen('Главная')),
          _branch(AppRoutes.learning, const _TabScreen('Обучение')),
          _branch(AppRoutes.tasks, const _TasksScreen()),
          _branch(AppRoutes.progress, const _TabScreen('Прогресс')),
          _branch(AppRoutes.more, const _MoreScreen(), [
            GoRoute(
              path: 'notes',
              builder: (context, state) => const _TabScreen('Заметки'),
            ),
          ]),
        ],
      ),
    ],
  );
  addTearDown(router.dispose);
  final container = ProviderContainer.test(
    overrides: [authProvider.overrideWith(() => _SignedIn(role))],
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

/// Taps a tab of the bottom bar by its label.
Future<void> _openTab(WidgetTester tester, String label) async {
  await tester.tap(
    find.descendant(of: find.byType(NavigationBar), matching: find.text(label)),
  );
  await tester.pump();
  await tester.pump(const Duration(seconds: 1));
}

void main() {
  group('tabs', () {
    testWidgets(
      'should_keep_a_tab_screen_and_its_state_when_another_tab_is_opened',
      (tester) async {
        await _pumpShell(tester);
        await tester.tap(find.byKey(const ValueKey('tap.Главная')));
        await tester.tap(find.byKey(const ValueKey('tap.Главная')));
        await tester.pump();

        await _openTab(tester, 'Прогресс');
        expect(find.text('Прогресс: 0'), findsOneWidget);
        expect(find.text('Главная: 2'), findsNothing);

        await _openTab(tester, 'Главная');
        expect(find.text('Главная: 2'), findsOneWidget);
        expect(_created['Главная'], 1);
      },
    );

    testWidgets(
      'should_keep_a_screen_opened_in_a_tab_and_hide_it_in_other_tabs',
      (tester) async {
        await _pumpShell(tester);
        await _openTab(tester, 'Ещё');
        await tester.tap(find.byKey(_openNotes));
        await tester.pump();
        await tester.pump(const Duration(seconds: 1));
        expect(find.text('Заметки: 0'), findsOneWidget);

        await _openTab(tester, 'Главная');
        expect(find.text('Заметки: 0'), findsNothing);
        expect(find.text('Главная: 0'), findsOneWidget);

        await _openTab(tester, 'Ещё');
        expect(find.text('Заметки: 0'), findsOneWidget);
        expect(_created['Заметки'], 1);
      },
    );

    testWidgets('should_open_the_tab_root_when_the_open_tab_is_tapped_again', (
      tester,
    ) async {
      await _pumpShell(tester, initialLocation: AppRoutes.notes);
      expect(find.text('Заметки: 0'), findsOneWidget);

      await _openTab(tester, 'Ещё');

      expect(find.text('Заметки: 0'), findsNothing);
      expect(find.byKey(_openNotes), findsOneWidget);
    });

    testWidgets(
      'should_open_the_tapped_tab_when_some_tabs_are_hidden_for_the_role',
      (tester) async {
        await _pumpShell(tester, role: UserRole.admin);
        expect(find.text('Прогресс'), findsNothing);

        await _openTab(tester, 'Ещё');
        expect(find.byKey(_openNotes), findsOneWidget);
        final bar = tester.widget<NavigationBar>(find.byType(NavigationBar));
        expect(bar.selectedIndex, 2);

        await _openTab(tester, 'Задачи');
        expect(find.byKey(_showMessage), findsOneWidget);
        expect(
          tester
              .widget<NavigationBar>(find.byType(NavigationBar))
              .selectedIndex,
          1,
        );
      },
    );
  });

  group('messages', () {
    testWidgets(
      'should_show_a_snack_bar_above_the_screen_button_when_the_screen_is_in_the_shell',
      (tester) async {
        await _pumpShell(tester, initialLocation: AppRoutes.tasks);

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

    testWidgets('should_keep_a_snack_bar_in_the_tab_that_showed_it', (
      tester,
    ) async {
      await _pumpShell(tester, initialLocation: AppRoutes.tasks);
      await _openTab(tester, 'Главная');
      await _openTab(tester, 'Задачи');
      await tester.tap(find.byKey(_showMessage));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 500));
      expect(find.text('Готово'), findsOneWidget);

      await _openTab(tester, 'Главная');

      expect(find.text('Готово'), findsNothing);
    });
  });
}
