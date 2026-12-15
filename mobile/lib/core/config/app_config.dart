/// Build-time configuration of the mobile app.
///
/// The API base URL defaults to the production backend and can be overridden
/// without code changes:
/// `flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080`
/// (10.0.2.2 is the host machine as seen from the Android emulator).
abstract final class AppConfig {
  static const String apiBaseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'https://flow-production-4705c5c8.up.railway.app',
  );

  /// Connect, send and receive timeout of every HTTP request.
  static const Duration httpTimeout = Duration(seconds: 15);
}
