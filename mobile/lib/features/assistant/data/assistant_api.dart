import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import 'models/assistant_command.dart';
import 'models/risk.dart';
import 'models/study_plan.dart';

/// «Помощник Флоу» endpoints (students only).
/// Contract: frontend/src/api/generated/assistant/assistant.ts and
/// backend `app.flow.assistant.api.AssistantController`.
class AssistantApi {
  const AssistantApi(this._client);

  final ApiClient _client;

  /// `GET /api/assistant/risks`: open tasks, the riskiest first.
  Future<List<Risk>> risks() async =>
      _list(await _client.get('/api/assistant/risks'), Risk.fromJson);

  /// `GET /api/assistant/plan?mode&days&perDay`: tasks spread over the days.
  Future<StudyPlan> plan(PlanParams params) async => StudyPlan.fromJson(
    _map(await _client.get('/api/assistant/plan', query: params.toQuery())),
  );

  /// `GET /api/assistant/actions`: commands the assistant can run.
  Future<List<AssistantCommand>> actions() async => _list(
    await _client.get('/api/assistant/actions'),
    AssistantCommand.fromJson,
  );

  /// `POST /api/assistant/actions/{actionId}` with `{"params": {...}}`.
  Future<AssistantReply> execute(
    String actionId, {
    Map<String, String> params = const {},
  }) async => AssistantReply.fromJson(
    _map(
      await _client.post(
        '/api/assistant/actions/${Uri.encodeComponent(actionId)}',
        body: {'params': params},
      ),
    ),
  );

  static Map<String, dynamic> _map(Object? json) {
    if (json is Map<String, dynamic>) return json;
    throw const ApiException(message: 'Некорректный ответ сервера');
  }

  static List<T> _list<T>(
    Object? json,
    T Function(Map<String, dynamic> item) fromJson,
  ) {
    if (json is! List) {
      throw const ApiException(message: 'Некорректный ответ сервера');
    }
    return json
        .whereType<Map<String, dynamic>>()
        .map(fromJson)
        .toList(growable: false);
  }
}

final assistantApiProvider = Provider<AssistantApi>(
  (ref) => AssistantApi(ref.watch(apiClientProvider)),
);
