import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_colors.dart';
import '../../../core/widgets/flow_badge.dart';
import '../data/models/task_kind.dart';

/// `15 декабря` and `15 декабря, 18:00`. Created on first use (after
/// main.dart has set the `ru` locale), not on every build.
final DateFormat _dayMonth = DateFormat('d MMMM');
final DateFormat _dayMonthTime = DateFormat('d MMMM, HH:mm');

String formatDayMonth(DateTime value) => _dayMonth.format(value);

String formatDayMonthTime(DateTime value) => _dayMonthTime.format(value);

/// `85`, `87,5`, `84,33`: the backend sends scores with two decimals.
String formatScore(num value) {
  var text = value.toStringAsFixed(2);
  text = text.replaceFirst(RegExp(r'0+$'), '').replaceFirst(RegExp(r'\.$'), '');
  return text.replaceAll('.', ',');
}

/// A score typed by the user: `85`, `87,5` or `87.5`. Null for anything else.
num? parseScore(String text) => num.tryParse(text.trim().replaceAll(',', '.'));

/// `85/100`, or just `85` when the task has no maximum.
String scoreText(double score, double? maxScore) => maxScore == null
    ? formatScore(score)
    : '${formatScore(score)}/${formatScore(maxScore)}';

/// «Срок: 15 декабря»: gray for finished tasks, otherwise by urgency
/// (overdue red, less than 3 days orange, else green).
FlowBadge deadlineBadge(DateTime deadline, {required String status}) =>
    FlowBadge(
      label: 'Срок: ${formatDayMonth(deadline)}',
      tone: status == TaskStatus.done
          ? FlowTone.gray
          : EntityStyles.deadlineTone(deadline),
    );

/// «Просрочено»: the deadline has passed and the work is still on the
/// student's side (not started or in progress). Handed-in and finished work is
/// never overdue for the student.
bool isOverdue(DateTime? deadline, String status, {DateTime? now}) {
  if (deadline == null) return false;
  if (status != TaskStatus.todo && status != TaskStatus.inProgress) {
    return false;
  }
  return deadline.isBefore(now ?? DateTime.now());
}

/// Red «Просрочено» badge, shown next to the deadline when [isOverdue].
const FlowBadge overdueBadge = FlowBadge(
  label: 'Просрочено',
  tone: FlowTone.red,
  icon: Icons.error_outline,
);
