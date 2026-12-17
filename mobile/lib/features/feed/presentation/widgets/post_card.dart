import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../data/models/feed_post.dart';
import '../feed_format.dart';
import 'author_avatar.dart';
import 'comments_section.dart';
import 'post_action_button.dart';

/// One post of the feed: the author and the time, the text, the heart with
/// the likes, the bubble with the comments (it opens them under the post) and,
/// for the student's own post, a trash button.
class PostCard extends StatefulWidget {
  const PostCard({
    super.key,
    required this.post,
    required this.mine,
    required this.onToggleLike,
    required this.onDelete,
    required this.onCommentCountChanged,
  });

  static Key keyOf(int postId) => Key('post.$postId');
  static Key likeKeyOf(int postId) => Key('post.$postId.like');
  static Key commentsKeyOf(int postId) => Key('post.$postId.comments');
  static Key deleteKeyOf(int postId) => Key('post.$postId.delete');

  final FeedPost post;

  /// The post is the student's own: it can be deleted.
  final bool mine;
  final VoidCallback onToggleLike;
  final VoidCallback onDelete;
  final void Function(int count) onCommentCountChanged;

  @override
  State<PostCard> createState() => _PostCardState();
}

class _PostCardState extends State<PostCard> {
  bool _commentsOpen = false;

  @override
  Widget build(BuildContext context) {
    final post = widget.post;
    final text = Theme.of(context).textTheme;
    final time = formatPostTime(post.createdAt);
    final likeAction = post.likedByMe ? 'Убрать лайк' : 'Поставить лайк';

    return FlowCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              AuthorAvatar(name: post.authorName),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      post.authorName,
                      style: text.titleSmall,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                    if (time.isNotEmpty)
                      Text(
                        time,
                        style: text.bodySmall?.copyWith(
                          color: AppColors.mutedForeground,
                        ),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                      ),
                  ],
                ),
              ),
              if (widget.mine)
                IconButton(
                  key: PostCard.deleteKeyOf(post.id),
                  tooltip: 'Удалить пост',
                  color: AppColors.mutedForeground,
                  icon: const Icon(Icons.delete_outline),
                  onPressed: widget.onDelete,
                ),
            ],
          ),
          const SizedBox(height: 12),
          Text(post.body, style: text.bodyMedium),
          const SizedBox(height: 4),
          Row(
            children: [
              PostActionButton(
                key: PostCard.likeKeyOf(post.id),
                icon: post.likedByMe ? Icons.favorite : Icons.favorite_border,
                count: post.likes,
                tooltip: likeAction,
                semanticsLabel: '$likeAction. Лайков: ${post.likes}',
                color: post.likedByMe
                    ? AppColors.danger
                    : AppColors.mutedForeground,
                onPressed: widget.onToggleLike,
              ),
              PostActionButton(
                key: PostCard.commentsKeyOf(post.id),
                icon: _commentsOpen
                    ? Icons.chat_bubble
                    : Icons.chat_bubble_outline,
                count: post.comments,
                tooltip: 'Комментарии: ${post.comments}',
                color: _commentsOpen
                    ? AppColors.primary
                    : AppColors.mutedForeground,
                onPressed: () => setState(() => _commentsOpen = !_commentsOpen),
              ),
            ],
          ),
          if (_commentsOpen)
            CommentsSection(
              post: post,
              onCountChanged: widget.onCommentCountChanged,
            ),
        ],
      ),
    );
  }
}
