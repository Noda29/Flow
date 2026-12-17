import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flow_mobile/core/api/api_client.dart';
import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flow_mobile/features/calendar/data/calendar_api.dart';
import 'package:flow_mobile/features/calendar/data/models/calendar_item.dart';
import 'package:flow_mobile/features/calendar/data/models/event_input.dart';
import 'package:flutter_test/flutter_test.dart';

/// Answers every request with [body] (or an empty 204 when it is null) and
/// remembers the request (no network).
class _StubAdapter implements HttpClientAdapter {
  _StubAdapter(this.body, {this.status});

  final Object? body;
  final int? status;
  RequestOptions? last;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    last = options;
    if (body == null) return ResponseBody.fromString('', status ?? 204);
    return ResponseBody.fromString(
      jsonEncode(body),
      status ?? 200,
      headers: {
        Headers.contentTypeHeader: ['application/json'],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

const Map<String, Object?> _lesson = {
  'itemType': 'LESSON',
  'sourceId': 3,
  'title': 'Математика',
  'subtype': 'LECTURE',
  'startsAt': '2026-12-16T03:00:00Z',
  'endsAt': '2026-12-16T04:30:00Z',
  'description': null,
};

const Map<String, Object?> _event = {
  'itemType': 'EVENT',
  'sourceId': 12,
  'title': 'Встреча',
  'subtype': 'PERSONAL',
  'startsAt': '2026-12-17T09:00:00Z',
  'endsAt': '2026-12-17T10:00:00Z',
  'description': 'Принести ноутбук',
};

final EventInput _input = EventInput(
  title: 'Встреча',
  description: 'Принести ноутбук',
  startsAt: DateTime.utc(2026, 12, 17, 9),
  endsAt: DateTime.utc(2026, 12, 17, 10),
);

void main() {
  CalendarApi apiWith(_StubAdapter adapter) {
    final dio = Dio(BaseOptions(baseUrl: 'https://api.test'))
      ..httpClientAdapter = adapter;
    return CalendarApi(
      ApiClient(tokenStorage: InMemoryTokenStorage('jwt'), dio: dio),
    );
  }

  group('items', () {
    test('should_ask_for_the_days_of_the_month_as_dates', () async {
      final adapter = _StubAdapter([_lesson, _event]);

      final items = await apiWith(adapter)
          .items(from: DateTime(2026, 12), to: DateTime(2026, 12, 31));

      expect(adapter.last!.method, 'GET');
      expect(adapter.last!.path, '/api/calendar');
      expect(adapter.last!.queryParameters, {
        'from': '2026-12-01',
        'to': '2026-12-31',
      });
      expect(items.map((i) => i.title), ['Математика', 'Встреча']);
      expect(items.first.kind, CalendarItemKind.lesson);
      expect(items.last.description, 'Принести ноутбук');
    });

    test('should_send_only_the_date_of_the_arguments', () async {
      final adapter = _StubAdapter(<Object>[]);

      await apiWith(adapter).items(
        from: DateTime(2027, 1, 5, 23, 59),
        to: DateTime(2027, 2, 9, 7, 30),
      );

      expect(adapter.last!.queryParameters, {
        'from': '2027-01-05',
        'to': '2027-02-09',
      });
    });

    test('should_write_dates_with_the_zeros_the_server_wants', () {
      expect(CalendarApi.isoDate(DateTime(2026, 3, 4)), '2026-03-04');
      expect(CalendarApi.isoDate(DateTime(2026, 12, 31)), '2026-12-31');
    });

    test('should_skip_entries_that_are_not_objects', () async {
      final adapter = _StubAdapter([_lesson, 'oops', 7, null]);

      final items = await apiWith(adapter)
          .items(from: DateTime(2026, 12), to: DateTime(2026, 12, 31));

      expect(items, hasLength(1));
    });

    test('should_refuse_an_answer_that_is_not_a_list', () async {
      final adapter = _StubAdapter({'items': <Object>[]});

      await expectLater(
        apiWith(adapter)
            .items(from: DateTime(2026, 12), to: DateTime(2026, 12, 31)),
        throwsA(
          isA<ApiException>().having(
            (e) => e.message,
            'message',
            'Некорректный ответ сервера',
          ),
        ),
      );
    });

    test('should_report_a_period_the_server_refuses_as_bad_request', () async {
      final adapter = _StubAdapter({
        'title': 'Bad Request',
        'detail': 'Период: от 1 до 62 дней, from <= to',
        'status': 400,
      }, status: 400);

      await expectLater(
        apiWith(adapter).items(from: DateTime(2026, 12), to: DateTime(2027, 6)),
        throwsA(isA<ApiException>().having((e) => e.statusCode, 'status', 400)),
      );
    });
  });

  group('createPersonalEvent', () {
    test('should_post_a_personal_event_and_return_its_id', () async {
      final adapter = _StubAdapter({
        'id': 41,
        'scope': 'PERSONAL',
        'title': 'Встреча',
        'description': 'Принести ноутбук',
        'startsAt': '2026-12-17T09:00:00Z',
        'endsAt': '2026-12-17T10:00:00Z',
        'ownerId': 4,
        'groupId': null,
      }, status: 201);

      final id = await apiWith(adapter).createPersonalEvent(_input);

      expect(id, 41);
      expect(adapter.last!.method, 'POST');
      expect(adapter.last!.path, '/api/calendar/events');
      final body = adapter.last!.data as Map<String, dynamic>;
      expect(body['scope'], 'PERSONAL');
      expect(body['title'], 'Встреча');
      expect(body['description'], 'Принести ноутбук');
      expect(
        DateTime.parse(body['startsAt'] as String)
            .isAtSameMomentAs(DateTime.utc(2026, 12, 17, 9)),
        isTrue,
      );
      expect(body.containsKey('groupId'), isFalse);
    });

    test('should_leave_the_description_out_when_there_is_none', () async {
      final adapter = _StubAdapter({'id': 42}, status: 201);

      await apiWith(adapter).createPersonalEvent(
        EventInput(
          title: 'Без описания',
          startsAt: DateTime.utc(2026, 12, 17, 9),
          endsAt: DateTime.utc(2026, 12, 17, 10),
        ),
      );

      expect(
        (adapter.last!.data as Map<String, dynamic>).containsKey('description'),
        isFalse,
      );
    });

    test('should_refuse_an_answer_without_an_id', () async {
      final adapter = _StubAdapter({'title': 'x'}, status: 201);

      await expectLater(
        apiWith(adapter).createPersonalEvent(_input),
        throwsA(isA<ApiException>()),
      );
    });

    test('should_report_the_field_the_server_refused', () async {
      final adapter = _StubAdapter({
        'title': 'Validation failed',
        'detail': 'Ошибка валидации',
        'status': 400,
        'errors': {'title': 'не должно быть пустым'},
      }, status: 400);

      await expectLater(
        apiWith(adapter).createPersonalEvent(_input),
        throwsA(
          isA<ApiException>()
              .having((e) => e.statusCode, 'status', 400)
              .having(
                (e) => e.fieldErrors['title'],
                'title error',
                'не должно быть пустым',
              ),
        ),
      );
    });
  });

  group('updateEvent and deleteEvent', () {
    test('should_put_the_new_values_without_a_scope', () async {
      final adapter = _StubAdapter({'id': 12});

      await apiWith(adapter).updateEvent(12, _input);

      expect(adapter.last!.method, 'PUT');
      expect(adapter.last!.path, '/api/calendar/events/12');
      final body = adapter.last!.data as Map<String, dynamic>;
      expect(body.containsKey('scope'), isFalse);
      expect(body['title'], 'Встреча');
    });

    test('should_delete_an_event_by_its_id', () async {
      final adapter = _StubAdapter(null);

      await apiWith(adapter).deleteEvent(12);

      expect(adapter.last!.method, 'DELETE');
      expect(adapter.last!.path, '/api/calendar/events/12');
    });

    test('should_report_somebody_elses_event_as_forbidden', () async {
      final adapter = _StubAdapter({
        'title': 'Forbidden',
        'detail': 'Изменять событие может только его автор',
        'status': 403,
      }, status: 403);

      await expectLater(
        apiWith(adapter).updateEvent(12, _input),
        throwsA(
          isA<ApiException>()
              .having((e) => e.statusCode, 'status', 403)
              .having((e) => e.isNotFound, 'isNotFound', isFalse),
        ),
      );
    });

    test('should_report_an_event_that_is_gone_as_not_found', () async {
      final adapter = _StubAdapter({
        'title': 'Not Found',
        'detail': 'Событие 12 не найдено',
        'status': 404,
      }, status: 404);

      await expectLater(
        apiWith(adapter).deleteEvent(12),
        throwsA(isA<ApiException>().having((e) => e.isNotFound, 'nf', isTrue)),
      );
    });
  });
}
