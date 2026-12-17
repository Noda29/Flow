import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/widgets/async_state_view.dart';
import '../../../core/widgets/flow_card.dart';
import '../application/feed_providers.dart';
import '../application/paged_items.dart';
import '../application/recommendations_providers.dart';
import '../data/models/feed_post.dart';
import '../data/models/feed_scope.dart';
import 'widgets/confirm_delete_dialog.dart';
import 'widgets/feed_scope_bar.dart';
import 'widgets/feed_snack_bar.dart';
import 'widgets/load_more_footer.dart';
import 'widgets/post_card.dart';
import 'widgets/post_composer_sheet.dart';
import 'widgets/recommended_authors.dart';

/// «Лента»: the campus posts (or only those of the authors the student
/// follows), newest first, under a row of recommended authors. A post can be
/// liked, its comments opened and written, and the student's own posts
/// deleted; a button writes a new one.
class FeedScreen extends StatelessWidget {
  const FeedScreen({super.key});

  static const Key composeButton = Key('feed.compose');
  static const Key loadMoreKey = Key('feed.loadMore');
  static const Key emptyKey = Key('feed.empty');

  @override
  Widget build(BuildContext context) {
    // The feed's own messenger. The app's one shows a SnackBar in the Scaffold
    // of the tabs, over «Написать»: that button lives in the feed's Scaffold
    // and makes room only for a SnackBar of its own Scaffold.
    return const ScaffoldMessenger(child: _FeedView());
  }
}

class _FeedView extends ConsumerStatefulWidget {
  const _FeedView();

  @override
  ConsumerState<_FeedView> createState() => _FeedViewState();
}

class _FeedViewState extends ConsumerState<_FeedView> {
  final ScrollController _scroll = ScrollController();

  @override
  void dispose() {
    _scroll.dispose();
    super.dispose();
  }

  Future<void> _compose() async {
    final messenger = ScaffoldMessenger.of(context);
    final published = await showPostComposerSheet(context);
    if (!published || !mounted) return;
    showFeedMessage(messenger, 'Пост опубликован');
    // The feed is read again from its first page; the new post is the first
    // one there. The list goes to the top after the frame that shows it:
    // a post inserted above what is on screen makes the list hold its place,
    // which would undo a scroll that had started earlier.
    try {
      await ref.read(feedProvider(ref.read(feedScopeProvider)).future);
    } catch (_) {
      // The feed shows its own error; the list still goes to the top.
    }
    await WidgetsBinding.instance.endOfFrame;
    if (mounted && _scroll.hasClients) {
      unawaited(
        _scroll.animateTo(
          0,
          duration: const Duration(milliseconds: 300),
          curve: Curves.easeOut,
        ),
      );
    }
  }

  /// Shows another feed from its first post.
  void _selectScope(FeedScope scope) {
    ref.read(feedScopeProvider.notifier).select(scope);
    if (_scroll.hasClients) _scroll.jumpTo(0);
  }

  Future<void> _pullToRefresh(FeedScope scope) async {
    final messenger = ScaffoldMessenger.of(context);
    unawaited(ref.read(recommendedAuthorsProvider.notifier).refresh());
    final updated = await ref.read(feedProvider(scope).notifier).refresh();
    if (!updated) showFeedMessage(messenger, 'Не удалось обновить ленту');
  }

  Future<void> _toggleLike(FeedScope scope, FeedPost post) async {
    final messenger = ScaffoldMessenger.of(context);
    try {
      await ref.read(feedProvider(scope).notifier).toggleLike(post.id);
    } catch (error) {
      showFeedMessage(
        messenger,
        ApiException.messageOf(error, fallback: 'Не удалось изменить лайк'),
      );
    }
  }

  Future<void> _delete(FeedScope scope, FeedPost post) async {
    final messenger = ScaffoldMessenger.of(context);
    final confirmed = await confirmDelete(
      context,
      title: 'Удалить пост?',
      message:
          'Пост и все комментарии к нему будут удалены без возможности '
          'восстановления.',
    );
    if (!confirmed) return;
    try {
      await ref.read(feedProvider(scope).notifier).deletePost(post.id);
      showFeedMessage(messenger, 'Пост удалён');
    } catch (error) {
      showFeedMessage(
        messenger,
        ApiException.messageOf(error, fallback: 'Не удалось удалить пост'),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final scope = ref.watch(feedScopeProvider);
    final feed = ref.watch(feedProvider(scope));
    final me = ref.watch(currentUserIdProvider);

    return Scaffold(
      appBar: AppBar(title: const Text('Лента')),
      floatingActionButton: FloatingActionButton.extended(
        key: FeedScreen.composeButton,
        tooltip: 'Новый пост',
        onPressed: _compose,
        icon: const Icon(Icons.edit_outlined),
        label: const Text('Написать'),
      ),
      body: Column(
        children: [
          FeedScopeBar(scope: scope, onSelected: _selectScope),
          Expanded(
            child: AsyncStateView<PagedItems<FeedPost>>(
              value: feed,
              onRetry: () => ref.invalidate(feedProvider(scope)),
              data: (page) => RefreshIndicator(
                onRefresh: () => _pullToRefresh(scope),
                child: _FeedList(
                  scope: scope,
                  page: page,
                  controller: _scroll,
                  me: me,
                  onLoadMore: () =>
                      ref.read(feedProvider(scope).notifier).loadMore(),
                  onToggleLike: (post) => _toggleLike(scope, post),
                  onDelete: (post) => _delete(scope, post),
                  onCommentCount: (post, count) => ref
                      .read(feedProvider(scope).notifier)
                      .setCommentCount(post.id, count),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// The recommended authors, then the posts (or a note that there are none),
/// then «Показать ещё».
class _FeedList extends StatelessWidget {
  const _FeedList({
    required this.scope,
    required this.page,
    required this.controller,
    required this.me,
    required this.onLoadMore,
    required this.onToggleLike,
    required this.onDelete,
    required this.onCommentCount,
  });

  final FeedScope scope;
  final PagedItems<FeedPost> page;
  final ScrollController controller;
  final int? me;
  final VoidCallback onLoadMore;
  final void Function(FeedPost post) onToggleLike;
  final void Function(FeedPost post) onDelete;
  final void Function(FeedPost post, int count) onCommentCount;

  @override
  Widget build(BuildContext context) {
    final posts = page.items;
    final rows = posts.isEmpty ? 1 : posts.length;

    return ListView.builder(
      controller: controller,
      physics: const AlwaysScrollableScrollPhysics(),
      // The bottom space keeps the last post clear of the «Написать» button.
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 96),
      itemCount: rows + 2,
      itemBuilder: (context, index) {
        if (index == 0) {
          return const Padding(
            padding: EdgeInsets.only(bottom: 12),
            child: RecommendedAuthors(),
          );
        }
        if (index == rows + 1) {
          return LoadMoreFooter<FeedPost>(
            page: page,
            buttonKey: FeedScreen.loadMoreKey,
            onLoad: onLoadMore,
          );
        }
        if (posts.isEmpty) return _EmptyFeed(scope: scope);
        final post = posts[index - 1];
        return Padding(
          padding: const EdgeInsets.only(bottom: 12),
          child: PostCard(
            key: PostCard.keyOf(post.id),
            post: post,
            mine: me != null && post.authorId == me,
            onToggleLike: () => onToggleLike(post),
            onDelete: () => onDelete(post),
            onCommentCountChanged: (count) => onCommentCount(post, count),
          ),
        );
      },
    );
  }
}

/// Said under the recommended authors when the feed has no posts.
class _EmptyFeed extends StatelessWidget {
  const _EmptyFeed({required this.scope});

  final FeedScope scope;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final following = scope == FeedScope.following;
    return FlowCard(
      key: FeedScreen.emptyKey,
      child: Column(
        children: [
          const DecoratedBox(
            decoration: BoxDecoration(
              color: AppColors.primarySoft,
              shape: BoxShape.circle,
            ),
            child: Padding(
              padding: EdgeInsets.all(12),
              child: Icon(
                Icons.dynamic_feed_outlined,
                color: AppColors.primary,
                size: 24,
              ),
            ),
          ),
          const SizedBox(height: 12),
          Text(
            following ? 'В подписках пока тихо' : 'Постов пока нет',
            textAlign: TextAlign.center,
            style: text.titleSmall,
          ),
          const SizedBox(height: 4),
          Text(
            following
                ? 'Подпишитесь на авторов или откройте «Все».'
                : 'Опубликуйте первый пост.',
            textAlign: TextAlign.center,
            style: text.bodySmall,
          ),
        ],
      ),
    );
  }
}
