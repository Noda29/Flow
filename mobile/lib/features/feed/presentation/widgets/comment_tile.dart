import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../data/models/post_comment.dart';
import '../feed_format.dart';
import 'author_avatar.dart';

/// One comment: the avatar, the author with the time, the text and, when the
/// student may delete it, a trash button.
class CommentTile extends StatelessWidget {
  const CommentTile({
    super.key,
    required this.comment,
    required this.canDelete,
    required this.onDelete,
  });

  static Key keyOf(int commentId) => Key('comment.$commentId');
  static Key deleteKeyOf(int commentId) => Key('comment.$commentId.delete');

  final PostComment comment;

  /// The author of the comment and the author of the post may delete it.
  final bool canDelete;
  final VoidCallback onDelete;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final time = formatPostTime(comment.createdAt);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 6),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          AuthorAvatar(name: comment.authorName, size: 32),
          const SizedBox(width: 10),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text.rich(
                  TextSpan(
                    children: [
                      TextSpan(
                        text: comment.authorName,
                        style: text.labelLarge?.copyWith(
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                      if (time.isNotEmpty)
                        TextSpan(
                          text: '  $time',
                          style: text.bodySmall?.copyWith(
                            color: AppColors.mutedForeground,
                          ),
                        ),
                    ],
                  ),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
                const SizedBox(height: 2),
                Text(comment.body, style: text.bodyMedium),
              ],
            ),
          ),
          if (canDelete)
            IconButton(
              key: deleteKeyOf(comment.id),
              tooltip: 'Удалить комментарий',
              visualDensity: VisualDensity.compact,
              iconSize: 20,
              color: AppColors.mutedForeground,
              icon: const Icon(Icons.delete_outline),
              onPressed: onDelete,
            ),
        ],
      ),
    );
  }
}
