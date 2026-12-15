import 'user.dart';

/// Where the session is. The router redirects by this state:
/// unknown/restore failed → /splash, unauthenticated → /login,
/// authenticated → the app.
sealed class AuthState {
  const AuthState();

  /// The signed-in user, or null in any other state.
  User? get user => null;
}

/// App just started; the saved token is being checked with `/api/users/me`.
final class AuthUnknown extends AuthState {
  const AuthUnknown();
}

/// The token could not be checked (no network, server down). The token is kept,
/// the splash screen offers «Повторить».
final class AuthRestoreFailed extends AuthState {
  const AuthRestoreFailed(this.message);

  final String message;
}

/// No valid token. [message] explains why, e.g. «Сессия истекла».
final class Unauthenticated extends AuthState {
  const Unauthenticated({this.message});

  final String? message;
}

final class Authenticated extends AuthState {
  const Authenticated(this.user);

  @override
  final User user;
}
