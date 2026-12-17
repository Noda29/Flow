import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/comments_providers.dart';
import '../../application/feed_providers.dart';
import '../../data/models/feed_post.dart';
import '../../data/models/post_comment.dart';
import 'comment_composer.dart';
import 'comment_tile.dart';
import 'confirm_delete_dialog.dart';
import 'feed_snack_bar.dart';
import 'load_more_footer.dart';

/// The comments under a post, opened inside its card: the list (the oldest
/// first), «Показать ещё», and the field to write a new one. The comments are
/// read when the panel opens and forgotten when it closes.
class CommentsSection extends ConsumerWidget {
  const CommentsSection({
    super.key,
    required this.post,
    required this.onCountChanged,
  });

  static Key loadMoreKey(int postId) => Key('comments.$postId.loadMore');
  static Key retryKey(int postId) => Key('comments.$postId.retry');

  final FeedPost post;

  /// The exact number of comments, as the server counts them: the card shows
  /// it in place of the number it had when the feed was read.
  final void Function(int count) onCountChanged;

  Future<void> _delete(
    BuildContext context,
    WidgetRef ref,
    PostComment comment,
  ) async {
    final messenger = ScaffoldMessenger.of(context);
    final confirmed = await confirmDelete(
      context,
      title: 'Удалить комментарий?',
      message: 'Комментарий будет удалён без возможности восстановления.',
    );
    if (!confirmed) return;
    try {
      await ref.read(commentsProvider(post.id).notifier).remove(comment.id);
      showFeedMessage(messenger, 'Комментарий удалён');
    } catch (error) {
      showFeedMessage(
        messenger,
        ApiException.messageOf(
          error,
          fallback: 'Не удалось удалить комментарий',
        ),
      );
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final provider = commentsProvider(post.id);
    ref.listen(provider, (previous, next) {
      final total = next.hasValue ? next.requireValue.total : null;
      final before = previous != null && previous.hasValue
          ? previous.requireValue.total
          : null;
      if (total != null && total != before) onCountChanged(total);
    });
    final comments = ref.watch(provider);
    final page = comments.hasValue ? comments.requireValue : null;
    final me = ref.watch(currentUserIdProvider);
    final text = Theme.of(context).textTheme;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const Divider(height: 24),
        if (page != null) ...[
          if (page.items.isEmpty)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 8),
              child: Text(
                'Комментариев пока нет',
                textAlign: TextAlign.center,
                style: text.bodySmall?.copyWith(
                  color: AppColors.mutedForeground,
                ),
              ),
            )
          else
            for (final comment in page.items)
              CommentTile(
                key: CommentTile.keyOf(comment.id),
                comment: comment,
                canDelete:
                    me != null &&
                    (comment.authorId == me || post.authorId == me),
                onDelete: () => _delete(context, ref, comment),
              ),
          Padding(
            padding: const EdgeInsets.only(top: 4, bottom: 8),
            child: LoadMoreFooter<PostComment>(
              page: page,
              buttonKey: loadMoreKey(post.id),
              onLoad: () => ref.read(provider.notifier).loadMore(),
            ),
          ),
          CommentComposer(
            postId: post.id,
            onSend: (text) => ref.read(provider.notifier).add(text),
          ),
        ] else if (comments.hasError)
          Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(
                ApiException.messageOf(
                  comments.error,
                  fallback: 'Не удалось загрузить комментарии',
                ),
                textAlign: TextAlign.center,
                style: text.bodySmall?.copyWith(color: AppColors.danger),
              ),
              const SizedBox(height: 8),
              Align(
                child: FlowButton(
                  key: retryKey(post.id),
                  label: 'Повторить',
                  icon: Icons.refresh,
                  variant: FlowButtonVariant.soft,
                  size: FlowButtonSize.sm,
                  onPressed: () => ref.invalidate(provider),
                ),
              ),
            ],
          )
        else
          Semantics(
            label: 'Загрузка комментариев',
            child: const Column(
              children: [
                Skeleton(height: 32),
                SizedBox(height: 8),
                Skeleton(height: 32),
              ],
            ),
          ),
      ],
    );
  }
}
