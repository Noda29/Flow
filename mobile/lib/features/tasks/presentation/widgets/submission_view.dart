import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../application/task_external_actions.dart';
import '../../data/models/submission.dart';
import 'task_snack_bar.dart';

/// What the student handed in: the link (tap opens the browser, the copy
/// button next to it copies the address) and the comment. Shows nothing when
/// nothing was attached.
class SubmissionView extends ConsumerWidget {
  const SubmissionView({super.key, this.link, this.comment});

  static const Key copyLinkButton = Key('submission.copyLink');
  static const Key openLinkTap = Key('submission.openLink');

  final String? link;
  final String? comment;

  Future<void> _open(BuildContext context, WidgetRef ref, String url) async {
    final messenger = ScaffoldMessenger.of(context);
    final actions = ref.read(taskExternalActionsProvider);
    final uri = Uri.tryParse(url);
    if (uri != null && await actions.openLink(uri)) return;
    await Clipboard.setData(ClipboardData(text: url));
    showTaskMessage(messenger, 'Не удалось открыть ссылку, она скопирована');
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final text = Theme.of(context).textTheme;
    final shownLink = link != null && isWebLink(link!) ? link : null;
    if (shownLink == null && comment == null) return const SizedBox.shrink();
    return Container(
      padding: const EdgeInsets.fromLTRB(12, 8, 4, 8),
      decoration: BoxDecoration(
        color: AppColors.surfaceMuted,
        borderRadius: BorderRadius.circular(AppRadii.control),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          if (shownLink != null)
            Row(
              children: [
                const Icon(Icons.link, size: 18, color: AppColors.primary),
                const SizedBox(width: 6),
                Expanded(
                  child: InkWell(
                    key: openLinkTap,
                    onTap: () => _open(context, ref, shownLink),
                    child: Padding(
                      padding: const EdgeInsets.symmetric(vertical: 8),
                      child: Text(
                        shownLink,
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                        style: text.bodySmall?.copyWith(
                          color: AppColors.primary,
                          decoration: TextDecoration.underline,
                          decorationColor: AppColors.primary,
                        ),
                      ),
                    ),
                  ),
                ),
                IconButton(
                  key: copyLinkButton,
                  tooltip: 'Копировать ссылку',
                  icon: const Icon(Icons.copy_outlined, size: 18),
                  onPressed: () async {
                    final messenger = ScaffoldMessenger.of(context);
                    await Clipboard.setData(ClipboardData(text: shownLink));
                    showTaskMessage(messenger, 'Ссылка скопирована');
                  },
                ),
              ],
            ),
          if (comment != null)
            Padding(
              padding: const EdgeInsets.only(right: 8, top: 2),
              child: Text(
                '«$comment»',
                style: text.bodySmall?.copyWith(
                  color: AppColors.mutedForeground,
                ),
              ),
            ),
        ],
      ),
    );
  }
}
