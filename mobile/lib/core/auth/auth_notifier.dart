import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../api/api_client.dart';
import '../api/api_exception.dart';
import 'auth_api.dart';
import 'auth_state.dart';
import 'token_storage.dart';
import 'user.dart';

/// Owns the session: restores it on start, signs in and out,
/// and reacts to an expired token reported by [ApiClient].
///
/// Screens read the user with `ref.watch(authProvider).user`.
class AuthNotifier extends Notifier<AuthState> {
  static const String sessionExpiredMessage = 'Сессия истекла, войдите снова';

  @override
  AuthState build() {
    final subscription = ref
        .watch(apiClientProvider)
        .unauthorized
        .listen((_) => _expire());
    ref.onDispose(subscription.cancel);
    return const AuthUnknown();
  }

  TokenStorage get _tokens => ref.read(tokenStorageProvider);
  AuthApi get _api => ref.read(authApiProvider);

  /// Called once on app start (and by «Повторить» on the splash screen).
  Future<void> restoreSession() async {
    state = const AuthUnknown();
    final token = await _tokens.read();
    if (!ref.mounted) return;
    if (token == null) {
      state = const Unauthenticated();
      return;
    }
    try {
      final user = await _api.me();
      if (ref.mounted) state = Authenticated(user);
    } on ApiException catch (e) {
      if (!ref.mounted) return;
      if (e.isUnauthorized) {
        await _tokens.clear();
        state = const Unauthenticated(message: sessionExpiredMessage);
      } else {
        state = AuthRestoreFailed(e.message);
      }
    }
  }

  /// Throws [ApiException] on failure; the login screen shows its message.
  Future<User> login({
    required String email,
    required String password,
    bool rememberMe = true,
  }) async {
    final result = await _api.login(
      email: email,
      password: password,
      rememberMe: rememberMe,
    );
    await _tokens.save(result.accessToken, persist: rememberMe);
    if (ref.mounted) state = Authenticated(result.user);
    return result.user;
  }

  Future<void> logout() async {
    await _tokens.clear();
    if (ref.mounted) state = const Unauthenticated();
  }

  void _expire() {
    if (state is Authenticated) {
      state = const Unauthenticated(message: sessionExpiredMessage);
    }
  }
}

final authProvider = NotifierProvider<AuthNotifier, AuthState>(
  AuthNotifier.new,
);
