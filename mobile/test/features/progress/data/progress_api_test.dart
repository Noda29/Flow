import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flow_mobile/core/api/api_client.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flow_mobile/features/progress/data/progress_api.dart';
import 'package:flutter_test/flutter_test.dart';

/// Answers every request with [body] and remembers the request (no network).
class _StubAdapter implements HttpClientAdapter {
  _StubAdapter(this.body);

  final Object body;
  RequestOptions? last;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    last = options;
    return ResponseBody.fromString(
      jsonEncode(body),
      200,
      headers: {
        Headers.contentTypeHeader: ['application/json'],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

void main() {
  ProgressApi apiWith(_StubAdapter adapter) {
    final dio = Dio(BaseOptions(baseUrl: 'https://api.test'))
      ..httpClientAdapter = adapter;
    return ProgressApi(
      ApiClient(tokenStorage: InMemoryTokenStorage('jwt'), dio: dio),
    );
  }

  test('should_call_month_endpoint_when_month_is_requested', () async {
    final adapter = _StubAdapter({'month': '2026-12', 'done': 1, 'total': 2});

    final month = await apiWith(adapter).month();

    expect(adapter.last?.path, '/api/progress/month');
    expect(month.summary.percent, 50);
  });

  test('should_call_week_endpoint_when_week_is_requested', () async {
    final adapter = _StubAdapter({'total': 0, 'days': []});

    await apiWith(adapter).week();

    expect(adapter.last?.path, '/api/progress/week');
  });

  test('should_ask_eight_weeks_when_trend_is_requested', () async {
    final adapter = _StubAdapter([
      {'weekStart': '2026-12-14', 'due': 1, 'onTime': 1},
    ]);

    final trend = await apiWith(adapter).trend();

    expect(adapter.last?.path, '/api/progress/trend');
    expect(adapter.last?.queryParameters, {'weeks': 8});
    expect(trend.single.onTime, 1);
  });

  test('should_call_courses_endpoint_when_courses_are_requested', () async {
    final adapter = _StubAdapter([
      {'courseId': 1, 'subjectName': 'БД', 'total': 1, 'done': 1},
    ]);

    final courses = await apiWith(adapter).courses();

    expect(adapter.last?.path, '/api/progress/courses');
    expect(courses.single.subjectName, 'БД');
  });
}
