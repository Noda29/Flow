import 'package:flow_mobile/core/auth/auth_state.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/core/router/app_router.dart';
import 'package:flow_mobile/core/router/app_routes.dart';
import 'package:flow_mobile/core/router/app_shell.dart';
import 'package:flutter_test/flutter_test.dart';

User _user(UserRole role) =>
    User(id: 1, email: 'u@flow.local', fullName: 'Тест', role: role);

void main() {
  group('authRedirect', () {
    test('should_open_login_when_user_is_signed_out', () {
      expect(
        authRedirect(const Unauthenticated(), AppRoutes.tasks),
        AppRoutes.login,
      );
      expect(authRedirect(const Unauthenticated(), AppRoutes.login), isNull);
    });

    test('should_show_splash_when_session_is_being_checked', () {
      expect(
        authRedirect(const AuthUnknown(), AppRoutes.dashboard),
        AppRoutes.splash,
      );
      expect(
        authRedirect(const AuthRestoreFailed('offline'), AppRoutes.splash),
        isNull,
      );
    });

    test('should_open_home_when_signed_in_user_is_on_login', () {
      final auth = Authenticated(_user(UserRole.student));

      expect(authRedirect(auth, AppRoutes.login), AppRoutes.dashboard);
      expect(authRedirect(auth, AppRoutes.notes), isNull);
    });

    test('should_open_home_when_role_has_no_access_to_screen', () {
      final teacher = Authenticated(_user(UserRole.teacher));
      final student = Authenticated(_user(UserRole.student));

      expect(authRedirect(teacher, AppRoutes.progress), AppRoutes.dashboard);
      expect(authRedirect(teacher, AppRoutes.assistant), AppRoutes.dashboard);
      expect(authRedirect(teacher, AppRoutes.learning), isNull);
      expect(authRedirect(student, AppRoutes.progress), isNull);
    });

    test('should_open_assistant_radar_when_user_is_curator_or_admin', () {
      for (final role in [UserRole.curator, UserRole.admin]) {
        expect(
          authRedirect(Authenticated(_user(role)), AppRoutes.assistant),
          isNull,
        );
      }
    });
  });

  group('bottom navigation', () {
    test('should_hide_student_tabs_when_user_is_admin', () {
      final labels = tabsFor(UserRole.admin).map((t) => t.label);

      expect(labels, ['Главная', 'Задачи', 'Ещё']);
    });

    test('should_select_the_tab_of_the_open_branch_when_tabs_are_hidden', () {
      final tabs = tabsFor(UserRole.admin);
      String selected(String path) =>
          tabs[selectedTabIndex(
                tabs,
                shellTabs.indexWhere((tab) => tab.path == path),
              )]
              .label;

      expect(selected(AppRoutes.dashboard), 'Главная');
      expect(selected(AppRoutes.tasks), 'Задачи');
      expect(selected(AppRoutes.more), 'Ещё');
    });
  });
}
