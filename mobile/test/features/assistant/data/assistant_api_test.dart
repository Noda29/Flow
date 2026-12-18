import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flow_mobile/core/api/api_client.dart';
import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flow_mobile/features/assistant/data/assistant_api.dart';
import 'package:flow_mobile/features/assistant/data/models/study_plan.dart';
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
  AssistantApi apiWith(_StubAdapter adapter) {
    final dio = Dio(BaseOptions(baseUrl: 'https://api.test'))
      ..httpClientAdapter = adapter;
    return AssistantApi(
      ApiClient(tokenStorage: InMemoryTokenStorage('jwt'), dio: dio),
    );
  }

  test('should_get_risks_when_risks_are_requested', () async {
    final adapter = _StubAdapter([
      {'assignmentId': 1, 'title': 'Курсовая', 'level': 'HIGH'},
    ]);

    final risks = await apiWith(adapter).risks();

    expect(adapter.last?.method, 'GET');
    expect(adapter.last?.path, '/api/assistant/risks');
    expect(risks.single.title, 'Курсовая');
  });

  test('should_send_mode_days_and_per_day_when_plan_is_requested', () async {
    final adapter = _StubAdapter({'mode': 'EARLIEST_DEADLINE', 'days': []});

    final plan = await apiWith(adapter).plan(
      const PlanParams(mode: PlanMode.earliestDeadline, days: 3, perDay: 1),
    );

    expect(adapter.last?.path, '/api/assistant/plan');
    expect(adapter.last?.queryParameters, {
      'mode': 'EARLIEST_DEADLINE',
      'days': 3,
      'perDay': 1,
    });
    expect(plan.mode, PlanMode.earliestDeadline);
  });

  test('should_post_params_when_command_is_executed', () async {
    final adapter = _StubAdapter({
      'actionId': 'make-plan',
      'message': 'План на 7 дн.',
      'items': [],
    });

    final reply = await apiWith(adapter)
        .execute('make-plan', params: {'mode': 'HIGHEST_RISK'});

    expect(adapter.last?.method, 'POST');
    expect(adapter.last?.path, '/api/assistant/actions/make-plan');
    expect(adapter.last?.data, {
      'params': {'mode': 'HIGHEST_RISK'},
    });
    expect(reply.message, 'План на 7 дн.');
  });

  test('should_get_commands_when_actions_are_requested', () async {
    final adapter = _StubAdapter([
      {'id': 'show-risks', 'title': 'Где я рискую не успеть'},
    ]);

    final commands = await apiWith(adapter).actions();

    expect(adapter.last?.path, '/api/assistant/actions');
    expect(commands.single.id, 'show-risks');
  });

  test('should_throw_api_exception_when_response_is_not_a_list', () async {
    final adapter = _StubAdapter({'unexpected': true});

    await expectLater(apiWith(adapter).risks(), throwsA(isA<ApiException>()));
  });

  test('should_get_radar_with_group_when_radar_is_requested', () async {
    final adapter = _StubAdapter({
      'summary': {'totalStudents': 1},
      'students': [
        {'studentId': 3, 'fullName': 'Анна', 'riskStatus': 'ATTENTION'},
      ],
    });

    final radar = await apiWith(adapter).riskRadar(groupId: 7);

    expect(adapter.last?.method, 'GET');
    expect(adapter.last?.path, '/api/assistant/curator/risk-radar');
    expect(adapter.last?.queryParameters, {'groupId': 7});
    expect(radar.students.single.fullName, 'Анна');
  });

  test(
    'should_post_user_id_and_return_chat_id_when_direct_chat_opened',
    () async {
      final adapter = _StubAdapter({'chatId': 42});

      final chatId = await apiWith(adapter).openDirectChat(3);

      expect(adapter.last?.method, 'POST');
      expect(adapter.last?.path, '/api/community/chats/direct');
      expect(adapter.last?.data, {'userId': 3});
      expect(chatId, 42);
    },
  );

  test('should_fail_when_direct_chat_answer_has_no_id', () async {
    final adapter = _StubAdapter({'chat': 'x'});

    expect(
      () => apiWith(adapter).openDirectChat(3),
      throwsA(isA<ApiException>()),
    );
  });
}
