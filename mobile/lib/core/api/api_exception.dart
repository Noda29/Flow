import 'dart:convert';

import 'package:dio/dio.dart';

/// Every failed API call ends up as an [ApiException].
///
/// The backend answers errors with an RFC 7807 ProblemDetail
/// (`{"title", "detail", "status", "errors"?: {field: message}}`),
/// so screens show [message] and forms can show [fieldErrors] next to inputs.
class ApiException implements Exception {
  const ApiException({
    required this.message,
    this.statusCode,
    this.title,
    this.detail,
    this.fieldErrors = const {},
  });

  /// Text that is safe to show to the user (Russian).
  final String message;

  /// HTTP status, or null when the server was not reached at all.
  final int? statusCode;
  final String? title;
  final String? detail;

  /// Bean Validation errors by request field name (`email` → «не должно быть пустым»).
  final Map<String, String> fieldErrors;

  static const String defaultMessage = 'Что-то пошло не так';
  static const String networkMessage =
      'Нет соединения с сервером. Проверьте интернет и попробуйте ещё раз';
  static const String timeoutMessage = 'Сервер не отвечает. Попробуйте ещё раз';

  bool get isUnauthorized => statusCode == 401;
  bool get isForbidden => statusCode == 403;
  bool get isNotFound => statusCode == 404;
  bool get isNetworkError => statusCode == null;

  /// Builds the exception from a ProblemDetail body. [body] may be a decoded
  /// map, a raw JSON string or anything else (then only the status is kept).
  factory ApiException.fromProblem(int? statusCode, Object? body) {
    final json = _asMap(body);
    final title = _nonBlank(json?['title']);
    final detail = _nonBlank(json?['detail']);
    final status = json?['status'] is int ? json!['status'] as int : statusCode;
    final errors = <String, String>{};
    final rawErrors = json?['errors'];
    if (rawErrors is Map) {
      rawErrors.forEach((key, value) {
        if (value != null) errors['$key'] = '$value';
      });
    }
    return ApiException(
      message: detail ?? title ?? _messageForStatus(status),
      statusCode: status,
      title: title,
      detail: detail,
      fieldErrors: Map.unmodifiable(errors),
    );
  }

  /// Maps any Dio failure (timeout, no network, HTTP error) to an [ApiException].
  factory ApiException.fromDioException(DioException error) {
    final inner = error.error;
    if (inner is ApiException) return inner;
    switch (error.type) {
      case DioExceptionType.connectionTimeout:
      case DioExceptionType.sendTimeout:
      case DioExceptionType.receiveTimeout:
      case DioExceptionType.transformTimeout:
        return const ApiException(message: timeoutMessage);
      case DioExceptionType.connectionError:
        return const ApiException(message: networkMessage);
      case DioExceptionType.badResponse:
        final response = error.response;
        return ApiException.fromProblem(response?.statusCode, response?.data);
      case DioExceptionType.cancel:
      case DioExceptionType.badCertificate:
      case DioExceptionType.unknown:
        return ApiException(
          message: error.response == null ? networkMessage : defaultMessage,
          statusCode: error.response?.statusCode,
        );
    }
  }

  /// User-facing text for any error caught in a screen.
  static String messageOf(Object? error, {String fallback = defaultMessage}) =>
      error is ApiException ? error.message : fallback;

  static Map<String, dynamic>? _asMap(Object? body) {
    if (body is Map<String, dynamic>) return body;
    if (body is Map) return body.map((k, v) => MapEntry('$k', v));
    if (body is String && body.trim().startsWith('{')) {
      try {
        final decoded = jsonDecode(body);
        if (decoded is Map<String, dynamic>) return decoded;
      } on FormatException {
        return null;
      }
    }
    return null;
  }

  static String? _nonBlank(Object? value) {
    if (value is! String) return null;
    final trimmed = value.trim();
    return trimmed.isEmpty ? null : trimmed;
  }

  static String _messageForStatus(int? status) => switch (status) {
    401 => 'Требуется вход',
    403 => 'Недостаточно прав для этого действия',
    404 => 'Не найдено',
    int s when s >= 500 => 'Ошибка сервера, попробуйте позже',
    _ => defaultMessage,
  };

  @override
  String toString() => 'ApiException($statusCode): $message';
}
