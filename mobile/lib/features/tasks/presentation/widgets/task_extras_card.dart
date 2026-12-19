import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../application/task_external_actions.dart';
import '../../data/models/task_details.dart';
import '../../data/task_ics.dart';
import '../task_links.dart';
import 'task_snack_bar.dart';

/// Links found in the description (open in the browser, copy when it cannot
/// be opened) and «Экспорт в календарь (.ics)» for a task with a deadline.
/// Shows nothing when there is neither.
class TaskExtrasCard extends ConsumerWidget {
  const TaskExtrasCard({super.key, required this.task, this.clock});

  static const exportKey = Key('task.exportIcs');
  static Key linkKey(int index) => Key('task.link.$index');

  final TaskDetails task;

  /// DTSTAMP of the file; the real time unless a test fixes it.
  final DateTime Function()? clock;

  /// Unique `http(s)` addresses of the description, in order.
  static List<Uri> linksOf(TaskDetails task) {
    final seen = <String>{};
    return [
      for (final part in splitLinks(task.description ?? ''))
        if (part.isLink && seen.add(part.uri.toString())) part.uri!,
    ];
  }

  Future<void> _open(BuildContext context, WidgetRef ref, Uri uri) async {
    final messenger = ScaffoldMessenger.of(context);
    final actions = ref.read(taskExternalActionsProvider);
    if (await actions.openLink(uri)) return;
    await actions.copyLink(uri);
    showTaskMessage(messenger, 'Не удалось открыть ссылку, она скопирована');
  }

  Future<void> _export(BuildContext context, WidgetRef ref) async {
    final messenger = ScaffoldMessenger.of(context);
    final ics = TaskIcs.build(task, now: (clock ?? DateTime.now)());
    if (ics == null) return;
    try {
      await ref
          .read(taskExternalActionsProvider)
          .shareIcs(ics, subject: task.title);
    } catch (_) {
      showTaskMessage(messenger, 'Не удалось экспортировать задачу');
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final links = linksOf(task);
    final canExport = task.deadline != null;
    if (links.isEmpty && !canExport) return const SizedBox.shrink();

    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          for (var i = 0; i < links.length; i++)
            Padding(
              padding: const EdgeInsets.only(bottom: 8),
              child: OutlinedButton.icon(
                key: linkKey(i),
                onPressed: () => _open(context, ref, links[i]),
                icon: const Icon(Icons.open_in_new, size: 18),
                label: Text(
                  links[i].host,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ),
            ),
          if (canExport)
            OutlinedButton.icon(
              key: exportKey,
              onPressed: () => _export(context, ref),
              icon: const Icon(Icons.calendar_month_outlined, size: 18),
              label: const Text('Экспорт в календарь (.ics)'),
            ),
        ],
      ),
    );
  }
}
