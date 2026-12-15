import 'package:dio/dio.dart';
import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('ApiException.fromProblem', () {
    test('should_use_detail_as_message_when_problem_has_detail', () {
      final e = ApiException.fromProblem(401, {
        'type': 'about:blank',
        'title': 'Не удалось войти',
        'status': 401,
        'detail': 'Неверный логин или пароль',
      });

      expect(e.statusCode, 401);
      expect(e.title, 'Не удалось войти');
      expect(e.detail, 'Неверный логин или пароль');
      expect(e.message, 'Неверный логин или пароль');
      expect(e.isUnauthorized, isTrue);
    });

    test('should_fall_back_to_title_when_detail_is_missing', () {
      final e = ApiException.fromProblem(404, {
        'title': 'Не найдено',
        'status': 404,
      });

      expect(e.message, 'Не найдено');
      expect(e.isNotFound, isTrue);
    });

    test('should_collect_field_errors_when_validation_failed', () {
      final e = ApiException.fromProblem(400, {
        'title': 'Ошибка валидации',
        'status': 400,
        'detail': 'Проверьте заполнение полей',
        'errors': {
          'email': 'не должно быть пустым',
          'password': 'слишком длинный',
        },
      });

      expect(e.message, 'Проверьте заполнение полей');
      expect(e.fieldErrors, {
        'email': 'не должно быть пустым',
        'password': 'слишком длинный',
      });
    });

    test('should_parse_json_string_when_body_was_not_decoded', () {
      final e = ApiException.fromProblem(
        409,
        '{"title":"Конфликт","status":409,"detail":"Аудитория занята"}',
      );

      expect(e.statusCode, 409);
      expect(e.message, 'Аудитория занята');
    });

    test('should_use_status_message_when_body_is_not_a_problem', () {
      expect(
        ApiException.fromProblem(500, '<html>').message,
        'Ошибка сервера, попробуйте позже',
      );
      expect(
        ApiException.fromProblem(403, null).message,
        'Недостаточно прав для этого действия',
      );
    });
  });

  group('ApiException.fromDioException', () {
    RequestOptions options() => RequestOptions(path: '/api/users/me');

    test('should_report_network_error_when_server_is_unreachable', () {
      final e = ApiException.fromDioException(
        DioException.connectionError(
          requestOptions: options(),
          reason: 'offline',
        ),
      );

      expect(e.isNetworkError, isTrue);
      expect(e.message, ApiException.networkMessage);
    });

    test('should_report_timeout_when_request_timed_out', () {
      final e = ApiException.fromDioException(
        DioException.receiveTimeout(
          timeout: const Duration(seconds: 15),
          requestOptions: options(),
        ),
      );

      expect(e.message, ApiException.timeoutMessage);
    });

    test('should_parse_problem_detail_when_response_is_an_error', () {
      final e = ApiException.fromDioException(
        DioException.badResponse(
          statusCode: 403,
          requestOptions: options(),
          response: Response(
            requestOptions: options(),
            statusCode: 403,
            data: {
              'title': 'Доступ запрещён',
              'status': 403,
              'detail': 'Недостаточно прав для этого действия',
            },
          ),
        ),
      );

      expect(e.isForbidden, isTrue);
      expect(e.message, 'Недостаточно прав для этого действия');
    });
  });
}
