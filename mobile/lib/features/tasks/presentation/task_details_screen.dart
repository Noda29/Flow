import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/auth/auth_notifier.dart';
import '../../../core/auth/user.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/widgets/async_state_view.dart';
import '../../../core/widgets/flow_badge.dart';
import '../../../core/widgets/flow_button.dart';
import '../../../core/widgets/flow_card.dart';
import '../application/tasks_providers.dart';
import '../data/models/task_details.dart';
import '../data/models/task_kind.dart';
import 'task_format.dart';
import 'widgets/advance_button.dart';
import 'widgets/submission_view.dart';
import 'widgets/task_extras_card.dart';
import 'widgets/task_snack_bar.dart';

/// A task as a card: description, deadline, author and the part of the
/// viewer. A student sees his status with the status button (and the team of
/// a group task); the teacher sees every student's work to accept, send back
/// and grade.
class TaskDetailsScreen extends ConsumerWidget {
  const TaskDetailsScreen({super.key, required this.taskId});

  final int taskId;

  static Route<void> route(int taskId) => MaterialPageRoute<void>(
    builder: (_) => TaskDetailsScreen(taskId: taskId),
  );

  /// Opens the card from the lists, on the ROOT navigator: above the tab bar.
  ///
  /// The shell's tab pages carry no key, so a tab switch only updates the page
  /// in place and a card pushed on the shell's own navigator would stay on top
  /// of the new tab. Over the tab bar no tab can be tapped while it is open.
  static Future<void> open(BuildContext context, int taskId) =>
      Navigator.of(context, rootNavigator: true).push(route(taskId));

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final details = ref.watch(taskDetailsProvider(taskId));
    final user = ref.watch(authProvider).user;
    final isTeacher = user?.role == UserRole.teacher;

    return Scaffold(
      appBar: AppBar(title: const Text('Задача')),
      body: AsyncStateView<TaskDetails>(
        value: details,
        onRetry: () => ref.invalidate(taskDetailsProvider(taskId)),
        data: (task) => ListView(
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
          children: [
            _Header(task: task),
            const SizedBox(height: 12),
            if (isTeacher) _Works(task: task) else ..._myPart(task, user?.id),
            const SizedBox(height: 12),
            TaskExtrasCard(task: task),
          ],
        ),
      ),
    );
  }

  /// The student's own status and, for a group task, the whole team.
  static List<Widget> _myPart(TaskDetails task, int? userId) {
    final mine = userId == null ? null : task.assignmentOf(userId);
    return [
      if (mine != null)
        FlowCard(
          title: 'Мой статус',
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Wrap(
                spacing: 8,
                runSpacing: 6,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  FlowBadge.taskStatus(mine.status),
                  if (mine.score != null)
                    Text(
                      'Оценка: ${scoreText(mine.score!, task.maxScore)}',
                      key: const Key('task.myScore'),
                    ),
                ],
              ),
              if (mine.submissionLink != null ||
                  mine.submissionComment != null) ...[
                const SizedBox(height: 10),
                SubmissionView(
                  link: mine.submissionLink,
                  comment: mine.submissionComment,
                ),
              ],
              if (advanceLabelFor(mine.status, task.kind) != null) ...[
                const SizedBox(height: 12),
                AdvanceButton(
                  taskId: task.taskId,
                  status: mine.status,
                  kind: task.kind,
                  title: task.title,
                  expand: true,
                  size: FlowButtonSize.lg,
                ),
              ],
            ],
          ),
        ),
      if (task.kind == TaskKind.group && task.assignments.length > 1) ...[
        const SizedBox(height: 12),
        FlowCard(
          title: 'Команда',
          child: Column(
            children: [
              for (final a in task.assignments)
                _PersonRow(name: a.student.fullName, status: a.status),
            ],
          ),
        ),
      ],
    ];
  }
}

class _Header extends StatelessWidget {
  const _Header({required this.task});

  final TaskDetails task;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final subject = task.subjectName;
    final author = task.author?.fullName;
    final deadline = task.deadline;
    final description = task.description?.trim();

    return FlowCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(task.title, style: text.titleLarge),
          const SizedBox(height: 8),
          Wrap(
            spacing: 8,
            runSpacing: 6,
            children: [
              if (task.kind != null) FlowBadge(label: task.kind!.label),
              if (subject != null && subject.isNotEmpty)
                FlowBadge(label: subject, tone: FlowTone.gray),
            ],
          ),
          const SizedBox(height: 12),
          if (deadline != null)
            _InfoRow(
              icon: Icons.event_outlined,
              text: 'Срок: ${formatDayMonthTime(deadline)}',
            ),
          if (author != null &&
              author.isNotEmpty &&
              task.kind != TaskKind.personal)
            _InfoRow(icon: Icons.person_outline, text: 'Автор: $author'),
          if (task.maxScore != null)
            _InfoRow(
              icon: Icons.star_outline,
              text: 'Максимальный балл: ${formatScore(task.maxScore!)}',
            ),
          const SizedBox(height: 8),
          Text(
            description == null || description.isEmpty
                ? 'Описания нет'
                : description,
            style: description == null || description.isEmpty
                ? text.bodyMedium?.copyWith(color: AppColors.mutedForeground)
                : text.bodyMedium,
          ),
        ],
      ),
    );
  }
}

class _InfoRow extends StatelessWidget {
  const _InfoRow({required this.icon, required this.text});

  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 4),
      child: Row(
        children: [
          Icon(icon, size: 16, color: AppColors.mutedForeground),
          const SizedBox(width: 6),
          Expanded(
            child: Text(
              text,
              style: Theme.of(context).textTheme.bodyMedium,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
            ),
          ),
        ],
      ),
    );
  }
}

class _PersonRow extends StatelessWidget {
  const _PersonRow({required this.name, required this.status});

  final String name;
  final String status;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        children: [
          Expanded(
            child: Text(
              name,
              style: Theme.of(context).textTheme.bodyMedium,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
            ),
          ),
          const SizedBox(width: 8),
          FlowBadge.taskStatus(status),
        ],
      ),
    );
  }
}

/// The teacher's part: one tile per student.
class _Works extends StatelessWidget {
  const _Works({required this.task});

  final TaskDetails task;

  @override
  Widget build(BuildContext context) {
    return FlowCard(
      title: 'Работы студентов',
      child: task.assignments.isEmpty
          ? Text(
              'Никому не назначено',
              style: Theme.of(context).textTheme.bodyMedium
                  ?.copyWith(color: AppColors.mutedForeground),
            )
          : Column(
              children: [
                for (var i = 0; i < task.assignments.length; i++) ...[
                  if (i > 0) const Divider(height: 24),
                  AssignmentTile(
                    key: ValueKey(
                      'assignment.${task.assignments[i].student.id}',
                    ),
                    taskId: task.taskId,
                    maxScore: task.maxScore,
                    assignment: task.assignments[i],
                  ),
                ],
              ],
            ),
    );
  }
}

/// A student's work: «Принять» / «Вернуть» while it waits for a check, a
/// score field once it is accepted. Every action answers with a SnackBar.
class AssignmentTile extends ConsumerStatefulWidget {
  const AssignmentTile({
    super.key,
    required this.taskId,
    required this.maxScore,
    required this.assignment,
  });

  static Key acceptKey(int studentId) => Key('assignment.accept.$studentId');
  static Key sendBackKey(int studentId) =>
      Key('assignment.sendBack.$studentId');
  static Key scoreFieldKey(int studentId) => Key('assignment.score.$studentId');
  static Key saveScoreKey(int studentId) =>
      Key('assignment.saveScore.$studentId');

  final int taskId;
  final double? maxScore;
  final TaskAssignment assignment;

  @override
  ConsumerState<AssignmentTile> createState() => _AssignmentTileState();
}

class _AssignmentTileState extends ConsumerState<AssignmentTile> {
  late final TextEditingController _score = TextEditingController(
    text: _scoreOf(widget.assignment),
  );
  bool _busy = false;
  String? _scoreError;

  static String _scoreOf(TaskAssignment a) =>
      a.score == null ? '' : formatScore(a.score!);

  @override
  void didUpdateWidget(AssignmentTile oldWidget) {
    super.didUpdateWidget(oldWidget);
    // The task was reloaded: show the score the backend has stored.
    if (oldWidget.assignment.score != widget.assignment.score) {
      _score.text = _scoreOf(widget.assignment);
    }
  }

  @override
  void dispose() {
    _score.dispose();
    super.dispose();
  }

  Future<void> _run(Future<void> Function() action, String success) async {
    final messenger = ScaffoldMessenger.of(context);
    setState(() => _busy = true);
    try {
      await action();
      showTaskMessage(messenger, success);
    } catch (error) {
      showTaskMessage(
        messenger,
        ApiException.messageOf(
          error,
          fallback: 'Не удалось выполнить действие',
        ),
      );
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  void _saveScore() {
    final value = parseScore(_score.text);
    final max = widget.maxScore;
    String? error;
    if (value == null) {
      error = 'Введите число';
    } else if (value < 0 || (max != null && value > max)) {
      error = max == null
          ? 'Оценка не может быть отрицательной'
          : 'От 0 до ${formatScore(max)}';
    }
    setState(() => _scoreError = error);
    if (error != null || value == null) return;
    final studentId = widget.assignment.student.id;
    _run(
      () =>
          ref.read(taskActionsProvider).score(widget.taskId, studentId, value),
      'Оценка сохранена',
    );
  }

  @override
  Widget build(BuildContext context) {
    final a = widget.assignment;
    final studentId = a.student.id;
    final actions = ref.read(taskActionsProvider);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          children: [
            Expanded(
              child: Text(
                a.student.fullName,
                style: Theme.of(context).textTheme.titleSmall,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
              ),
            ),
            const SizedBox(width: 8),
            FlowBadge.taskStatus(a.status),
          ],
        ),
        if (a.submissionLink != null || a.submissionComment != null) ...[
          const SizedBox(height: 8),
          SubmissionView(link: a.submissionLink, comment: a.submissionComment),
        ],
        if (a.status == TaskStatus.submitted) ...[
          const SizedBox(height: 10),
          Row(
            children: [
              Expanded(
                child: FlowButton(
                  key: AssignmentTile.acceptKey(studentId),
                  label: 'Принять',
                  variant: FlowButtonVariant.soft,
                  size: FlowButtonSize.sm,
                  expand: true,
                  onPressed: _busy
                      ? null
                      : () => _run(
                          () => actions.accept(widget.taskId, studentId),
                          'Работа принята',
                        ),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: FlowButton(
                  key: AssignmentTile.sendBackKey(studentId),
                  label: 'Вернуть',
                  variant: FlowButtonVariant.outline,
                  size: FlowButtonSize.sm,
                  expand: true,
                  onPressed: _busy
                      ? null
                      : () => _run(
                          () => actions.sendBack(widget.taskId, studentId),
                          'Работа возвращена на доработку',
                        ),
                ),
              ),
            ],
          ),
        ],
        if (a.status == TaskStatus.done) ...[
          const SizedBox(height: 10),
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: TextField(
                  key: AssignmentTile.scoreFieldKey(studentId),
                  controller: _score,
                  enabled: !_busy,
                  keyboardType: const TextInputType.numberWithOptions(
                    decimal: true,
                  ),
                  textInputAction: TextInputAction.done,
                  onSubmitted: (_) => _saveScore(),
                  decoration: InputDecoration(
                    hintText: 'Оценка',
                    isDense: true,
                    errorText: _scoreError,
                    suffixText: widget.maxScore == null
                        ? null
                        : '/ ${formatScore(widget.maxScore!)}',
                  ),
                ),
              ),
              const SizedBox(width: 8),
              FlowButton(
                key: AssignmentTile.saveScoreKey(studentId),
                label: 'Оценить',
                variant: FlowButtonVariant.soft,
                loading: _busy,
                onPressed: _saveScore,
              ),
            ],
          ),
        ],
      ],
    );
  }
}
