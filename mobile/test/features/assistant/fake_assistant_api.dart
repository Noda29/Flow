import 'dart:async';

import 'package:flow_mobile/features/assistant/data/assistant_api.dart';
import 'package:flow_mobile/features/assistant/data/models/assistant_command.dart';
import 'package:flow_mobile/features/assistant/data/models/risk.dart';
import 'package:flow_mobile/features/assistant/data/models/risk_radar.dart';
import 'package:flow_mobile/features/assistant/data/models/study_plan.dart';

/// AssistantApi without HTTP. Each `*Result` is a value, an error to throw,
/// or a [Completer] whose future is returned (to keep the card loading).
class FakeAssistantApi implements AssistantApi {
  Object risksResult = const <Risk>[];
  Object planResult = _emptyPlan;
  Object actionsResult = const <AssistantCommand>[];
  Object executeResult = const AssistantReply(actionId: '', message: '');
  Object radarResult = const RiskRadar();
  Object openChatResult = 1;

  int riskCalls = 0;
  final List<PlanParams> planCalls = [];
  final List<(String, Map<String, String>)> executeCalls = [];
  final List<int?> radarCalls = [];
  final List<int> openChatCalls = [];

  static const StudyPlan _emptyPlan = StudyPlan(
    mode: PlanMode.highestRisk,
    days: [],
    unplanned: [],
  );

  Future<T> _answer<T>(Object result) {
    if (result is Completer<T>) return result.future;
    if (result is T) return Future<T>.value(result as T);
    return Future<T>.error(result);
  }

  @override
  Future<List<Risk>> risks() {
    riskCalls++;
    return _answer(risksResult);
  }

  @override
  Future<StudyPlan> plan(PlanParams params) {
    planCalls.add(params);
    return _answer(planResult);
  }

  @override
  Future<List<AssistantCommand>> actions() => _answer(actionsResult);

  @override
  Future<AssistantReply> execute(
    String actionId, {
    Map<String, String> params = const {},
  }) {
    executeCalls.add((actionId, params));
    return _answer(executeResult);
  }

  @override
  Future<RiskRadar> riskRadar({int? groupId}) {
    radarCalls.add(groupId);
    return _answer(radarResult);
  }

  @override
  Future<int> openDirectChat(int userId) {
    openChatCalls.add(userId);
    return _answer(openChatResult);
  }
}
