import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../data/models/authored_task.dart';
import '../../data/models/student_task.dart';
import '../../data/models/task_kind.dart';
import '../task_format.dart';
import 'advance_button.dart';

/// «Предмет · Вид задачи», e.g. `Базы данных · От преподавателя`.
String _caption(String? subjectName, TaskKind? kind) => [
  if (subjectName != null && subjectName.isNotEmpty) subjectName,
  ?kind?.label,
].join(' · ');

/// One task of the student: title, status, deadline, score and the status
/// button. Tapping the card opens the task.
class TaskTile extends StatelessWidget {
  const TaskTile({super.key, required this.task, required this.onOpen});

  final StudentTask task;
  final VoidCallback onOpen;

  /// Who is behind the task: the teacher or the team (nothing for a personal one).
  String? get _people {
    switch (task.kind) {
      case TaskKind.teacher:
        final author = task.author?.fullName;
        return author == null || author.isEmpty ? null : 'От: $author';
      case TaskKind.group:
        final team = [
          for (final person in task.assignees)
            if (person.fullName.isNotEmpty) person.fullName,
        ];
        return team.isEmpty ? null : 'Команда: ${team.join(', ')}';
      case TaskKind.personal || null:
        return null;
    }
  }

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final caption = _caption(task.subjectName, task.kind);
    final people = _people;
    final deadline = task.deadline;
    final score = task.score;
    final max = task.maxScore;

    return _OpenableCard(
      onOpen: onOpen,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            task.title,
            style: text.titleSmall,
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
          ),
          if (caption.isNotEmpty) ...[
            const SizedBox(height: 2),
            Text(
              caption,
              style: text.bodySmall,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
            ),
          ],
          const SizedBox(height: 10),
          Wrap(
            spacing: 8,
            runSpacing: 6,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              if (deadline != null)
                deadlineBadge(deadline, status: task.status),
              FlowBadge.taskStatus(task.status),
              if (score != null)
                Text(
                  scoreText(score, max),
                  style: text.labelMedium?.copyWith(
                    // Colored by the share of the maximum, like the grades.
                    color: max != null && max > 0
                        ? EntityStyles.gradeColor(score / max * 100)
                        : AppColors.foreground,
                  ),
                ),
            ],
          ),
          if (people != null) ...[
            const SizedBox(height: 8),
            Row(
              children: [
                const Icon(
                  Icons.person_outline,
                  size: 16,
                  color: AppColors.mutedForeground,
                ),
                const SizedBox(width: 4),
                Expanded(
                  child: Text(
                    people,
                    style: text.bodySmall,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
              ],
            ),
          ],
          if (task.advanceLabel != null) ...[
            const SizedBox(height: 10),
            Align(
              alignment: Alignment.centerRight,
              child: AdvanceButton(
                taskId: task.taskId,
                status: task.status,
                kind: task.kind,
              ),
            ),
          ],
        ],
      ),
    );
  }
}

/// One task of the teacher: how many works wait for a check and how many are done.
class AuthoredTaskTile extends StatelessWidget {
  const AuthoredTaskTile({super.key, required this.task, required this.onOpen});

  final AuthoredTask task;
  final VoidCallback onOpen;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final caption = _caption(task.subjectName, task.kind);
    final deadline = task.deadline;

    return _OpenableCard(
      onOpen: onOpen,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            task.title,
            style: text.titleSmall,
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
          ),
          if (caption.isNotEmpty) ...[
            const SizedBox(height: 2),
            Text(
              caption,
              style: text.bodySmall,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
            ),
          ],
          const SizedBox(height: 10),
          Wrap(
            spacing: 8,
            runSpacing: 6,
            children: [
              if (deadline != null)
                FlowBadge(
                  label: 'Срок: ${formatDayMonth(deadline)}',
                  tone: FlowTone.gray,
                ),
              FlowBadge(
                label: 'На проверке: ${task.submitted}',
                tone: FlowTone.orange,
              ),
              FlowBadge(
                label: 'Готово: ${task.doneCapped} из ${task.assigned}',
                tone: FlowTone.green,
              ),
            ],
          ),
        ],
      ),
    );
  }
}

/// A card that opens the task. A screen reader calls it a button: FlowCard
/// itself does not say that it can be pressed.
class _OpenableCard extends StatelessWidget {
  const _OpenableCard({required this.onOpen, required this.child});

  final VoidCallback onOpen;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      container: true,
      button: true,
      child: FlowCard(onTap: onOpen, child: child),
    );
  }
}
