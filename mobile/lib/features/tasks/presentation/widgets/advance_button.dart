import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/tasks_providers.dart';
import '../../data/models/task_kind.dart';
import 'submit_work_sheet.dart';
import 'task_snack_bar.dart';

/// The student's status button: «Взять в работу» → «Сдать на проверку»
/// (a personal task: «Завершить»). Shows nothing when there is nothing to do.
/// «Сдать на проверку» opens [SubmitWorkSheet] for a link and a comment; the
/// other steps go at once. The result, good or bad, comes back in a SnackBar.
class AdvanceButton extends ConsumerStatefulWidget {
  const AdvanceButton({
    super.key,
    required this.taskId,
    required this.status,
    required this.kind,
    required this.title,
    this.expand = false,
    this.size = FlowButtonSize.sm,
  });

  static Key keyOf(int taskId) => Key('task.advance.$taskId');

  final int taskId;
  final String status;
  final TaskKind? kind;

  /// Shown at the top of the «Сдать на проверку» sheet.
  final String title;
  final bool expand;
  final FlowButtonSize size;

  @override
  ConsumerState<AdvanceButton> createState() => _AdvanceButtonState();
}

class _AdvanceButtonState extends ConsumerState<AdvanceButton> {
  bool _busy = false;

  bool get _handsIn =>
      widget.status == TaskStatus.inProgress &&
      widget.kind != TaskKind.personal;

  Future<void> _advance() async {
    if (_handsIn) {
      return showSubmitWorkSheet(
        context,
        taskId: widget.taskId,
        title: widget.title,
      );
    }
    final messenger = ScaffoldMessenger.of(context);
    final success = advanceSuccessMessage(widget.status, widget.kind);
    setState(() => _busy = true);
    try {
      await ref.read(taskActionsProvider).advance(widget.taskId);
      showTaskMessage(messenger, success);
    } catch (error) {
      showTaskMessage(
        messenger,
        ApiException.messageOf(error, fallback: 'Не удалось изменить статус'),
      );
    } finally {
      // The list may have reloaded and dropped this button meanwhile.
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final label = advanceLabelFor(widget.status, widget.kind);
    if (label == null) return const SizedBox.shrink();
    return FlowButton(
      key: AdvanceButton.keyOf(widget.taskId),
      label: label,
      variant: widget.size == FlowButtonSize.sm
          ? FlowButtonVariant.soft
          : FlowButtonVariant.primary,
      size: widget.size,
      expand: widget.expand,
      loading: _busy,
      onPressed: _advance,
    );
  }
}
