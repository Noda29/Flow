import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../api/api_client.dart';
import '../api/api_exception.dart';
import 'user.dart';

/// `LoginResponse` of `POST /api/auth/login`.
class LoginResult {
  const LoginResult({
    required this.accessToken,
    required this.tokenType,
    required this.user,
    this.expiresAt,
  });

  final String accessToken;
  final String tokenType;
  final DateTime? expiresAt;
  final User user;

  factory LoginResult.fromJson(Map<String, dynamic> json) {
    final token = json['accessToken'];
    final user = json['user'];
    if (token is! String || token.isEmpty || user is! Map<String, dynamic>) {
      throw const ApiException(message: 'Некорректный ответ сервера');
    }
    final expiresAt = json['expiresAt'];
    return LoginResult(
      accessToken: token,
      tokenType: json['tokenType'] as String? ?? 'Bearer',
      expiresAt: expiresAt is String ? DateTime.tryParse(expiresAt) : null,
      user: User.fromJson(user),
    );
  }

  Map<String, dynamic> toJson() => {
    'accessToken': accessToken,
    'tokenType': tokenType,
    'expiresAt': expiresAt?.toIso8601String(),
    'user': user.toJson(),
  };
}

/// Identity endpoints. Contract: frontend/src/api/generated/auth, users.
class AuthApi {
  const AuthApi(this._client);

  final ApiClient _client;

  /// `POST /api/auth/login` → JWT and the user. Wrong password → ApiException 401.
  Future<LoginResult> login({
    required String email,
    required String password,
    bool rememberMe = true,
  }) async {
    final json = await _client.post(
      '/api/auth/login',
      body: {'email': email, 'password': password, 'rememberMe': rememberMe},
    );
    return LoginResult.fromJson(_asMap(json));
  }

  /// `GET /api/users/me` → who owns the saved token.
  Future<User> me() async =>
      User.fromJson(_asMap(await _client.get('/api/users/me')));

  static Map<String, dynamic> _asMap(Object? json) {
    if (json is Map<String, dynamic>) return json;
    throw const ApiException(message: 'Некорректный ответ сервера');
  }
}

final authApiProvider = Provider<AuthApi>(
  (ref) => AuthApi(ref.watch(apiClientProvider)),
);
