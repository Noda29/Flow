import '../auth/user.dart';

/// Every route path of the app. Navigate with these constants, not string
/// literals: `context.go(AppRoutes.tasks)`, `context.push(AppRoutes.notes)`.
abstract final class AppRoutes {
  static const String splash = '/splash';
  static const String login = '/login';

  // Bottom navigation tabs.
  static const String dashboard = '/';
  static const String learning = '/learning';
  static const String tasks = '/tasks';
  static const String progress = '/progress';
  static const String more = '/more';

  // Screens opened from «Ещё» (nested under /more, so they get a back arrow).
  static const String assistant = '/more/assistant';
  static const String notes = '/more/notes';
  static const String feed = '/more/feed';
  static const String community = '/more/community';
  static const String calendar = '/more/calendar';
  static const String notifications = '/more/notifications';
  static const String profile = '/more/profile';

  /// Routes closed to some roles (mirrors RequireRole in the web router).
  static const Map<String, AppArea> restricted = {
    learning: AppArea.learning,
    progress: AppArea.progress,
    assistant: AppArea.assistant,
  };

  /// The area that guards [location], or null when every role may open it.
  static AppArea? areaOf(String location) {
    for (final entry in restricted.entries) {
      if (location == entry.key || location.startsWith('${entry.key}/')) {
        return entry.value;
      }
    }
    return null;
  }
}
