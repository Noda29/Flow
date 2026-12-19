import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/auth/auth_state.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/profile/data/models/profile.dart';
import 'package:flow_mobile/features/profile/data/profile_api.dart';
import 'package:flow_mobile/features/profile/presentation/profile_screen.dart';
import 'package:flow_mobile/features/profile/presentation/widgets/student_id_card.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

/// ProfileApi without HTTP: a [Profile], an error, or a [Completer].
class FakeProfileApi implements ProfileApi {
  FakeProfileApi(this.result);

  Object result;
  int calls = 0;

  @override
  Future<Profile> load() {
    calls++;
    final r = result;
    if (r is Completer<Profile>) return r.future;
    if (r is Profile) return Future.value(r);
    return Future.error(r);
  }
}

class _SignedIn extends AuthNotifier {
  @override
  AuthState build() => const Authenticated(
    User(
      id: 1,
      email: 'begaim@flow.edu',
      fullName: 'Бегайым',
      role: UserRole.student,
    ),
  );
}

const _student = Profile(
  id: 1,
  email: 'begaim.keneshbekovna.very.long.address@flow.edu',
  fullName: 'Кенешбекова Бегайым Кенешбековна',
  role: UserRole.student,
  groupId: 3,
  groupCode: 'D-23-2',
);

void main() {
  late ProviderContainer container;

  /// Phone of 360×740 logical px: any overflow fails the test.
  Future<void> pump(WidgetTester tester, ProfileApi api) async {
    tester.view.devicePixelRatio = 2;
    tester.view.physicalSize = const Size(720, 1480);
    addTearDown(tester.view.reset);
    container = ProviderContainer.test(
      overrides: [
        profileApiProvider.overrideWithValue(api),
        tokenStorageProvider.overrideWithValue(InMemoryTokenStorage('t')),
        authProvider.overrideWith(_SignedIn.new),
      ],
    );
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          home: const ProfileScreen(),
        ),
      ),
    );
    await tester.pump();
  }

  test('should_read_user_and_keep_group_code_when_parsed', () {
    final p = Profile.fromJson({
      'id': 7,
      'email': 'aidar@flow.edu',
      'fullName': 'Айдар Асакеев',
      'role': 'TEACHER',
    }, groupCode: null);

    expect(p.role, UserRole.teacher);
    expect(p.initial, 'А');
    expect(p.groupId, isNull);
    expect(Profile.fromJson(_student.toJson()).groupId, 3);
    expect(Profile.fromJson({}).initial, '?');
  });

  testWidgets('should_show_skeleton_when_profile_is_loading', (tester) async {
    await pump(tester, FakeProfileApi(Completer<Profile>()));

    expect(find.byType(Skeleton), findsWidgets);
  });

  testWidgets('should_show_error_and_reload_when_retry_is_pressed', (
    tester,
  ) async {
    final api = FakeProfileApi(const ApiException(message: 'Нет сети'));
    await pump(tester, api);

    expect(find.text('Нет сети'), findsOneWidget);

    api.result = _student;
    await tester.tap(find.text('Повторить'));
    await tester.pump();
    await tester.pump();

    expect(api.calls, 2);
    // The group is in the «Группа» field and on the student ID card.
    expect(find.text('D-23-2'), findsNWidgets(2));
  });

  testWidgets('should_show_card_of_student_without_overflow_when_loaded', (
    tester,
  ) async {
    await pump(tester, FakeProfileApi(_student));

    // Header, student ID card and the «ФИО» field.
    expect(find.text('Кенешбекова Бегайым Кенешбековна'), findsNWidgets(3));
    expect(find.byType(StudentIdCard), findsOneWidget);
    expect(find.text('FLOW-00001'), findsOneWidget);
    expect(find.text('Группа'), findsNWidgets(2));
    expect(find.text('D-23-2'), findsNWidgets(2));
    expect(tester.takeException(), isNull);
  });

  testWidgets('should_not_show_group_when_user_is_teacher', (tester) async {
    await pump(
      tester,
      FakeProfileApi(
        const Profile(
          id: 7,
          email: 'aidar@flow.edu',
          fullName: 'Айдар Асакеев',
          role: UserRole.teacher,
        ),
      ),
    );

    expect(find.text('Преподаватель'), findsNWidgets(2));
    expect(find.text('Группа'), findsNothing);
    expect(find.byType(StudentIdCard), findsNothing);
  });

  testWidgets('should_sign_out_only_when_logout_is_confirmed', (tester) async {
    await pump(tester, FakeProfileApi(_student));
    // The student ID card pushes «Выйти» below the fold of a 740 px phone.
    await tester.scrollUntilVisible(
      find.byKey(ProfileScreen.logoutButton),
      200,
    );

    await tester.tap(find.byKey(ProfileScreen.logoutButton));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Отмена'));
    await tester.pumpAndSettle();
    expect(container.read(authProvider), isA<Authenticated>());

    await tester.tap(find.byKey(ProfileScreen.logoutButton));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(TextButton, 'Выйти'));
    await tester.pumpAndSettle();
    expect(container.read(authProvider), isA<Unauthenticated>());
  });
}
