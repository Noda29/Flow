import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import 'models/assistant_command.dart';
import 'models/risk.dart';
import 'models/risk_radar.dart';
import 'models/study_plan.dart';

/// «Помощник Флоу» endpoints: risks, plan and commands (students), the risk
/// radar (curators and administrators) and opening a direct chat from it.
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

  /// `GET /api/assistant/curator/risk-radar[?groupId]`: students of the
  /// visible groups, the most urgent first.
  Future<RiskRadar> riskRadar({int? groupId}) async => RiskRadar.fromJson(
    _map(
      await _client.get(
        '/api/assistant/curator/risk-radar',
        query: groupId == null ? null : {'groupId': groupId},
      ),
    ),
  );

  /// `POST /api/community/chats/direct` with `{"userId": ...}`: the direct
  /// chat with the student (created on first use); returns its id.
  /// The same endpoint the community screen uses (web `useOpenDirect`).
  Future<int> openDirectChat(int userId) async {
    final json = _map(
      await _client.post(
        '/api/community/chats/direct',
        body: {'userId': userId},
      ),
    );
    final chatId = json['chatId'];
    if (chatId is num) return chatId.toInt();
    throw const ApiException(message: 'Некорректный ответ сервера');
  }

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
