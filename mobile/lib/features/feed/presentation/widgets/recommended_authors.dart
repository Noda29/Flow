import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../application/recommendations_providers.dart';
import '../../data/models/recommended_author.dart';
import 'author_avatar.dart';
import 'feed_snack_bar.dart';

/// «Рекомендуемые авторы»: classmates who write, in a row that scrolls
/// sideways, each with «Подписаться». The block is not there when the server
/// has nobody to suggest, and a failure to load it does not touch the feed.
class RecommendedAuthors extends ConsumerWidget {
  const RecommendedAuthors({super.key});

  static const Key blockKey = Key('feed.authors');
  static const Key retryKey = Key('feed.authors.retry');
  static Key cardKeyOf(int authorId) => Key('feed.author.$authorId');
  static Key followKeyOf(int authorId) => Key('feed.author.$authorId.follow');

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final value = ref.watch(recommendedAuthorsProvider);
    final authors = value.hasValue ? value.requireValue : null;
    if (authors != null && authors.isEmpty) return const SizedBox.shrink();
    final text = Theme.of(context).textTheme;

    final Widget content;
    if (authors != null) {
      content = SingleChildScrollView(
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsets.symmetric(horizontal: 16),
        child: IntrinsicHeight(
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              for (final author in authors)
                Padding(
                  padding: const EdgeInsets.only(right: 12),
                  child: _AuthorCard(
                    key: cardKeyOf(author.id),
                    author: author,
                    onFollow: () => ref
                        .read(recommendedAuthorsProvider.notifier)
                        .follow(author.id),
                  ),
                ),
            ],
          ),
        ),
      );
    } else if (value.hasError) {
      content = Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(
              'Не удалось загрузить рекомендации',
              textAlign: TextAlign.center,
              style: text.bodySmall?.copyWith(color: AppColors.danger),
            ),
            const SizedBox(height: 8),
            Align(
              child: FlowButton(
                key: retryKey,
                label: 'Повторить',
                icon: Icons.refresh,
                variant: FlowButtonVariant.soft,
                size: FlowButtonSize.sm,
                onPressed: () => ref.invalidate(recommendedAuthorsProvider),
              ),
            ),
          ],
        ),
      );
    } else {
      content = const Padding(
        padding: EdgeInsets.symmetric(horizontal: 16),
        child: Skeleton(height: 120),
      );
    }

    return FlowCard(
      key: blockKey,
      padding: const EdgeInsets.symmetric(vertical: 16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: Text('Рекомендуемые авторы', style: text.titleMedium),
          ),
          const SizedBox(height: 12),
          content,
        ],
      ),
    );
  }
}

class _AuthorCard extends StatefulWidget {
  const _AuthorCard({super.key, required this.author, required this.onFollow});

  final RecommendedAuthor author;
  final Future<void> Function() onFollow;

  @override
  State<_AuthorCard> createState() => _AuthorCardState();
}

class _AuthorCardState extends State<_AuthorCard> {
  bool _busy = false;

  Future<void> _follow() async {
    final messenger = ScaffoldMessenger.of(context);
    final name = widget.author.fullName;
    setState(() => _busy = true);
    try {
      await widget.onFollow();
      showFeedMessage(messenger, 'Вы подписались на $name');
    } catch (error) {
      showFeedMessage(
        messenger,
        ApiException.messageOf(error, fallback: 'Не удалось подписаться'),
      );
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final author = widget.author;
    return SizedBox(
      width: 152,
      child: DecoratedBox(
        decoration: BoxDecoration(
          color: AppColors.surfaceMuted,
          borderRadius: AppRadii.controlRadius,
          border: Border.all(color: AppColors.border),
        ),
        child: Padding(
          padding: const EdgeInsets.all(12),
          child: Column(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Column(
                children: [
                  AuthorAvatar(name: author.fullName, size: 44),
                  const SizedBox(height: 8),
                  Text(
                    author.fullName,
                    textAlign: TextAlign.center,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: Theme.of(context).textTheme.labelLarge,
                  ),
                ],
              ),
              const SizedBox(height: 12),
              FlowButton(
                key: RecommendedAuthors.followKeyOf(author.id),
                label: 'Подписаться',
                variant: FlowButtonVariant.soft,
                size: FlowButtonSize.sm,
                loading: _busy,
                expand: true,
                onPressed: _follow,
              ),
            ],
          ),
        ),
      ),
    );
  }
}
