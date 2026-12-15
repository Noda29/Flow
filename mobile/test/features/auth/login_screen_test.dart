import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/auth_api.dart';
import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/auth/auth_state.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/auth/presentation/login_screen.dart';
import 'package:flow_mobile/main.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

const _student = User(
  id: 1,
  email: 'student@flow.local',
  fullName: 'Гузель К.',
  role: UserRole.student,
  groupId: 3,
);

/// AuthApi without HTTP: records the call and answers with [result] or throws [error].
class FakeAuthApi implements AuthApi {
  FakeAuthApi({this.error});

  final Object? error;
  final List<Map<String, Object>> calls = [];

  @override
  Future<LoginResult> login({
    required String email,
    required String password,
    bool rememberMe = true,
  }) async {
    calls.add({'email': email, 'password': password, 'rememberMe': rememberMe});
    if (error != null) throw error!;
    return const LoginResult(
      accessToken: 'jwt-token',
      tokenType: 'Bearer',
      user: _student,
    );
  }

  @override
  Future<User> me() async => _student;
}

void main() {
  late InMemoryTokenStorage tokens;

  setUp(() => tokens = InMemoryTokenStorage());

  /// Phone of 360×740 logical px: any overflow fails the test.
  void usePhoneScreen(WidgetTester tester) {
    tester.view.devicePixelRatio = 2;
    tester.view.physicalSize = const Size(720, 1480);
    addTearDown(tester.view.reset);
  }

  ProviderContainer container(FakeAuthApi api) => ProviderContainer.test(
    overrides: [
      authApiProvider.overrideWithValue(api),
      tokenStorageProvider.overrideWithValue(tokens),
    ],
  );

  Future<void> pumpLogin(WidgetTester tester, ProviderContainer c) async {
    usePhoneScreen(tester);
    // No saved token → restoreSession() ends in Unauthenticated.
    await c.read(authProvider.notifier).restoreSession();
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: c,
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          home: const LoginScreen(),
        ),
      ),
    );
  }

  Future<void> fillAndSubmit(
    WidgetTester tester,
    String email,
    String password,
  ) async {
    await tester.enterText(find.byKey(LoginScreen.emailField), email);
    await tester.enterText(find.byKey(LoginScreen.passwordField), password);
    await tester.tap(find.byKey(LoginScreen.submitButton));
    await tester.pumpAndSettle();
  }

  testWidgets('should_show_validation_errors_when_fields_are_empty', (
    tester,
  ) async {
    final api = FakeAuthApi();
    await pumpLogin(tester, container(api));

    await tester.tap(find.byKey(LoginScreen.submitButton));
    await tester.pumpAndSettle();

    expect(find.text('Введите email'), findsOneWidget);
    expect(find.text('Введите пароль'), findsOneWidget);
    expect(api.calls, isEmpty);
  });

  testWidgets('should_reject_email_when_format_is_invalid', (tester) async {
    final api = FakeAuthApi();
    await pumpLogin(tester, container(api));

    await fillAndSubmit(tester, 'not-an-email', 'secret');

    expect(find.text('Некорректный email'), findsOneWidget);
    expect(api.calls, isEmpty);
  });

  testWidgets('should_show_message_when_password_is_wrong', (tester) async {
    final api = FakeAuthApi(
      error: ApiException.fromProblem(401, {
        'title': 'Не удалось войти',
        'status': 401,
        'detail': 'Неверный логин или пароль',
      }),
    );
    final c = container(api);
    await pumpLogin(tester, c);

    await fillAndSubmit(tester, 'student@flow.local', 'wrong');

    expect(find.text('Неверный логин или пароль'), findsOneWidget);
    expect(tokens.token, isNull);
    expect(c.read(authProvider), isA<Unauthenticated>());
  });

  testWidgets('should_show_problem_detail_when_server_fails', (tester) async {
    final api = FakeAuthApi(
      error: ApiException.fromProblem(500, {
        'title': 'Внутренняя ошибка',
        'status': 500,
        'detail': 'Что-то пошло не так, попробуйте позже',
      }),
    );
    await pumpLogin(tester, container(api));

    await fillAndSubmit(tester, 'student@flow.local', 'secret');

    expect(find.text('Что-то пошло не так, попробуйте позже'), findsOneWidget);
  });

  testWidgets('should_store_token_and_sign_in_when_credentials_are_valid', (
    tester,
  ) async {
    final api = FakeAuthApi();
    final c = container(api);
    await pumpLogin(tester, c);

    await fillAndSubmit(tester, '  student@flow.local ', 'secret-pass');

    expect(api.calls.single, {
      'email': 'student@flow.local',
      'password': 'secret-pass',
      'rememberMe': true,
    });
    expect(tokens.token, 'jwt-token');
    expect(c.read(authProvider).user?.fullName, 'Гузель К.');
  });

  testWidgets('should_open_home_tab_when_login_succeeds_in_app', (
    tester,
  ) async {
    usePhoneScreen(tester);
    final c = container(FakeAuthApi());
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: c,
        child: const FlowApp(useGoogleFonts: false),
      ),
    );
    await tester.pumpAndSettle();

    // No saved token → the router redirected to /login.
    expect(find.text('С возвращением!'), findsOneWidget);

    await fillAndSubmit(tester, 'student@flow.local', 'secret-pass');

    expect(find.text('С возвращением!'), findsNothing);
    expect(find.byType(NavigationBar), findsOneWidget);
    expect(find.text('Прогресс'), findsOneWidget);
  });
}
