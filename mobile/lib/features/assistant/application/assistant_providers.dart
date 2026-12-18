import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/auth/auth_notifier.dart';
import '../../../core/auth/user.dart';
import '../data/assistant_api.dart';
import '../data/models/assistant_command.dart';
import '../data/models/risk.dart';
import '../data/models/risk_radar.dart';
import '../data/models/study_plan.dart';

/// No automatic retry: a failed card shows ErrorView with «Повторить» at once
/// (and pull-to-refresh does not hang while Riverpod retries in background).
Duration? _noRetry(int retryCount, Object error) => null;

/// Role of the signed-in user: curators and administrators get the risk radar
/// instead of the student's assistant. Null while signed out.
final assistantRoleProvider = Provider.autoDispose<UserRole?>(
  (ref) => ref.watch(authProvider).user?.role,
);

/// Whether the risk radar replaces the student's cards for [role].
bool seesRiskRadar(UserRole? role) =>
    role == UserRole.curator || role == UserRole.admin;

/// «Радар рисков»: students of the curator's groups (all groups for admin).
final riskRadarProvider = FutureProvider.autoDispose<RiskRadar>(
  (ref) => ref.watch(assistantApiProvider).riskRadar(),
  retry: _noRetry,
);

/// Status chosen in the radar filter; null shows everyone.
class RadarFilterNotifier extends Notifier<RadarStatus?> {
  @override
  RadarStatus? build() => null;

  /// Tapping the chosen status again clears the filter.
  void toggle(RadarStatus status) => state = state == status ? null : status;
}

final radarFilterProvider =
    NotifierProvider.autoDispose<RadarFilterNotifier, RadarStatus?>(
      RadarFilterNotifier.new,
    );

/// Opens (or creates) a direct chat with a student. State: id of the student
/// whose chat is being opened, so only that card shows a spinner.
class DirectChatNotifier extends Notifier<int?> {
  static const String failedMessage = 'Не удалось открыть чат';

  @override
  int? build() => null;

  /// The chat id, `null` if another open request is already running, or throws
  /// [ApiException] with a user-facing message.
  Future<int?> open(int studentId) async {
    if (state != null) return null;
    state = studentId;
    try {
      return await ref.read(assistantApiProvider).openDirectChat(studentId);
    } catch (error) {
      throw ApiException(
        message: ApiException.messageOf(error, fallback: failedMessage),
      );
    } finally {
      if (ref.mounted && state == studentId) state = null;
    }
  }
}

final directChatProvider =
    NotifierProvider.autoDispose<DirectChatNotifier, int?>(
      DirectChatNotifier.new,
    );

/// Risk of missing deadlines, riskiest first.
final risksProvider = FutureProvider.autoDispose<List<Risk>>(
  (ref) => ref.watch(assistantApiProvider).risks(),
  retry: _noRetry,
);

/// Parameters of the study plan chosen on the screen (mode, days, per day).
class PlanParamsNotifier extends Notifier<PlanParams> {
  @override
  PlanParams build() => const PlanParams();

  void setMode(PlanMode mode) => state = state.copyWith(mode: mode);

  void setDays(int days) => state = state.copyWith(days: days);

  void setPerDay(int perDay) => state = state.copyWith(perDay: perDay);
}

final planParamsProvider =
    NotifierProvider.autoDispose<PlanParamsNotifier, PlanParams>(
      PlanParamsNotifier.new,
    );

/// The plan for the current [planParamsProvider]; reloads when they change.
final studyPlanProvider = FutureProvider.autoDispose<StudyPlan>(
  (ref) => ref.watch(assistantApiProvider).plan(ref.watch(planParamsProvider)),
  retry: _noRetry,
);

/// Commands of the assistant (buttons).
final assistantCommandsProvider =
    FutureProvider.autoDispose<List<AssistantCommand>>(
      (ref) => ref.watch(assistantApiProvider).actions(),
      retry: _noRetry,
    );

/// What happens with the last command: running, answered or failed.
class CommandState {
  const CommandState({this.runningId, this.reply, this.error});

  /// Id of the command being executed now, or null.
  final String? runningId;

  /// The last successful answer.
  final AssistantReply? reply;

  /// User-facing error of the last command.
  final String? error;

  bool get isRunning => runningId != null;
}

/// Runs assistant commands one at a time. After a command the risks and the
/// plan are reloaded: «Обновить оценку рисков» changes them on the server.
class AssistantCommandNotifier extends Notifier<CommandState> {
  static const String failedMessage = 'Не удалось выполнить команду';

  @override
  CommandState build() => const CommandState();

  Future<void> run(AssistantCommand command) async {
    if (state.isRunning) return;
    state = CommandState(runningId: command.id, reply: state.reply);
    try {
      // The current plan parameters go along, so «Составить план» answers
      // with the same plan as the card above; other commands ignore them.
      final reply = await ref
          .read(assistantApiProvider)
          .execute(
            command.id,
            params: ref.read(planParamsProvider).toActionParams(),
          );
      if (!ref.mounted) return;
      state = CommandState(reply: reply);
      ref
        ..invalidate(risksProvider)
        ..invalidate(studyPlanProvider);
    } catch (error) {
      if (!ref.mounted) return;
      // The previous successful answer stays on screen under the error.
      state = CommandState(
        reply: state.reply,
        error: ApiException.messageOf(error, fallback: failedMessage),
      );
    }
  }
}

final assistantCommandProvider =
    NotifierProvider.autoDispose<AssistantCommandNotifier, CommandState>(
      AssistantCommandNotifier.new,
    );
