import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../data/models/submission.dart';
import 'task_snack_bar.dart';

/// What the student handed in: the link (selectable, with a copy button: the
/// app has no browser launcher yet) and the comment. Shows nothing when
/// nothing was attached.
class SubmissionView extends StatelessWidget {
  const SubmissionView({super.key, this.link, this.comment});

  static const Key copyLinkButton = Key('submission.copyLink');

  final String? link;
  final String? comment;

  @override
  Widget build(BuildContext context) {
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
                  child: SelectableText(
                    shownLink,
                    maxLines: 2,
                    style: text.bodySmall?.copyWith(color: AppColors.primary),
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
