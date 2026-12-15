import 'dart:async';

import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../auth/token_storage.dart';
import '../config/app_config.dart';
import 'api_exception.dart';

/// The single HTTP entry point of the app. Feature repositories call
/// [get]/[post]/[put]/[patch]/[delete] with paths like `/api/tasks/my`
/// and get decoded JSON back (Map, List, num, String or null).
///
/// * `Authorization: Bearer <token>` is added to every request automatically.
/// * Every failure is thrown as [ApiException] (ProblemDetail already parsed).
/// * A 401 on an authenticated request clears the token and emits
///   [unauthorized]; the auth notifier then switches to signed-out state
///   and the router redirects to /login.
class ApiClient {
  ApiClient({
    required this._tokenStorage,
    String baseUrl = AppConfig.apiBaseUrl,
    Dio? dio,
  }) : dio =
           dio ??
           Dio(
             BaseOptions(
               baseUrl: baseUrl,
               connectTimeout: AppConfig.httpTimeout,
               sendTimeout: AppConfig.httpTimeout,
               receiveTimeout: AppConfig.httpTimeout,
               headers: const {'Accept': 'application/json'},
             ),
           ) {
    this.dio.interceptors.add(
      InterceptorsWrapper(onRequest: _attachToken, onError: _handleError),
    );
  }

  final Dio dio;
  final TokenStorage _tokenStorage;
  final StreamController<void> _unauthorized =
      StreamController<void>.broadcast();

  /// Fires when the server rejected our token (expired or revoked).
  Stream<void> get unauthorized => _unauthorized.stream;

  Future<dynamic> get(String path, {Map<String, dynamic>? query}) =>
      _send(() => dio.get<dynamic>(path, queryParameters: query));

  Future<dynamic> post(
    String path, {
    Object? body,
    Map<String, dynamic>? query,
  }) =>
      _send(() => dio.post<dynamic>(path, data: body, queryParameters: query));

  Future<dynamic> put(
    String path, {
    Object? body,
    Map<String, dynamic>? query,
  }) => _send(() => dio.put<dynamic>(path, data: body, queryParameters: query));

  Future<dynamic> patch(
    String path, {
    Object? body,
    Map<String, dynamic>? query,
  }) =>
      _send(() => dio.patch<dynamic>(path, data: body, queryParameters: query));

  Future<dynamic> delete(
    String path, {
    Object? body,
    Map<String, dynamic>? query,
  }) => _send(
    () => dio.delete<dynamic>(path, data: body, queryParameters: query),
  );

  void close() {
    _unauthorized.close();
    dio.close();
  }

  Future<dynamic> _send(Future<Response<dynamic>> Function() request) async {
    try {
      final response = await request();
      return response.data;
    } on DioException catch (e) {
      throw ApiException.fromDioException(e);
    }
  }

  Future<void> _attachToken(
    RequestOptions options,
    RequestInterceptorHandler handler,
  ) async {
    final token = await _tokenStorage.read();
    if (token != null && !options.headers.containsKey('Authorization')) {
      options.headers['Authorization'] = 'Bearer $token';
    }
    handler.next(options);
  }

  Future<void> _handleError(
    DioException error,
    ErrorInterceptorHandler handler,
  ) async {
    final sentToken = error.requestOptions.headers.containsKey('Authorization');
    // A 401 without a token is a wrong password on /login, not an expired session.
    if (error.response?.statusCode == 401 && sentToken) {
      await _tokenStorage.clear();
      if (!_unauthorized.isClosed) _unauthorized.add(null);
    }
    handler.next(error);
  }
}

final apiClientProvider = Provider<ApiClient>((ref) {
  final client = ApiClient(tokenStorage: ref.watch(tokenStorageProvider));
  ref.onDispose(client.close);
  return client;
});
