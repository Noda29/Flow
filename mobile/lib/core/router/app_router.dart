import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../features/assistant/presentation/assistant_screen.dart';
import '../../features/auth/presentation/login_screen.dart';
import '../../features/calendar/presentation/calendar_screen.dart';
import '../../features/community/presentation/community_screen.dart';
import '../../features/dashboard/presentation/dashboard_screen.dart';
import '../../features/feed/presentation/feed_screen.dart';
import '../../features/learning/presentation/learning_screen.dart';
import '../../features/notes/presentation/notes_screen.dart';
import '../../features/notifications/presentation/notifications_screen.dart';
import '../../features/profile/presentation/profile_screen.dart';
import '../../features/progress/presentation/progress_screen.dart';
import '../../features/tasks/presentation/tasks_screen.dart';
import '../auth/auth_notifier.dart';
import '../auth/auth_state.dart';
import 'app_routes.dart';
import 'app_shell.dart';
import 'more_screen.dart';
import 'splash_screen.dart';

/// Where to send the user for the current session state, or null to stay.
///
/// * session being checked or check failed → /splash
/// * signed out → /login
/// * signed in on /splash or /login → home
/// * signed in on a screen closed to the role → home
String? authRedirect(AuthState auth, String location) {
  switch (auth) {
    case AuthUnknown() || AuthRestoreFailed():
      return location == AppRoutes.splash ? null : AppRoutes.splash;
    case Unauthenticated():
      return location == AppRoutes.login ? null : AppRoutes.login;
    case Authenticated(:final user):
      if (location == AppRoutes.splash || location == AppRoutes.login) {
        return AppRoutes.dashboard;
      }
      final area = AppRoutes.areaOf(location);
      if (area != null && !user.role.canAccess(area)) {
        return AppRoutes.dashboard;
      }
      return null;
  }
}

/// Tab roots switch without a slide animation, like a real tab bar.
Page<void> _tab(Widget child) => NoTransitionPage<void>(child: child);

final appRouterProvider = Provider<GoRouter>((ref) {
  // GoRouter re-runs redirect whenever this notifier ticks (login, logout, 401).
  final refresh = ValueNotifier<int>(0);
  ref.listen(authProvider, (_, _) => refresh.value++);

  final router = GoRouter(
    initialLocation: AppRoutes.splash,
    refreshListenable: refresh,
    redirect: (context, state) =>
        authRedirect(ref.read(authProvider), state.matchedLocation),
    routes: [
      GoRoute(
        path: AppRoutes.splash,
        builder: (context, state) => const SplashScreen(),
      ),
      GoRoute(
        path: AppRoutes.login,
        builder: (context, state) => const LoginScreen(),
      ),
      ShellRoute(
        builder: (context, state, child) =>
            AppShell(location: state.matchedLocation, child: child),
        routes: [
          GoRoute(
            path: AppRoutes.dashboard,
            pageBuilder: (context, state) => _tab(const DashboardScreen()),
          ),
          GoRoute(
            path: AppRoutes.learning,
            pageBuilder: (context, state) => _tab(const LearningScreen()),
          ),
          GoRoute(
            path: AppRoutes.tasks,
            pageBuilder: (context, state) => _tab(const TasksScreen()),
          ),
          GoRoute(
            path: AppRoutes.progress,
            pageBuilder: (context, state) => _tab(const ProgressScreen()),
          ),
          GoRoute(
            path: AppRoutes.more,
            pageBuilder: (context, state) => _tab(const MoreScreen()),
            routes: [
              GoRoute(
                path: 'assistant',
                builder: (context, state) => const AssistantScreen(),
              ),
              GoRoute(
                path: 'notes',
                builder: (context, state) => const NotesScreen(),
              ),
              GoRoute(
                path: 'feed',
                builder: (context, state) => const FeedScreen(),
              ),
              GoRoute(
                path: 'community',
                builder: (context, state) => const CommunityScreen(),
              ),
              GoRoute(
                path: 'calendar',
                builder: (context, state) => const CalendarScreen(),
              ),
              GoRoute(
                path: 'notifications',
                builder: (context, state) => const NotificationsScreen(),
              ),
              GoRoute(
                path: 'profile',
                builder: (context, state) => const ProfileScreen(),
              ),
            ],
          ),
        ],
      ),
    ],
  );

  ref.onDispose(() {
    router.dispose();
    refresh.dispose();
  });
  return router;
});
