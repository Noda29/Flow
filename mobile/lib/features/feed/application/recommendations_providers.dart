import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/feed_api.dart';
import '../data/models/feed_scope.dart';
import '../data/models/recommended_author.dart';
import 'feed_providers.dart';

/// No automatic retry: the block shows its error with «Повторить» at once.
Duration? _noRetry(int retryCount, Object error) => null;

/// «Рекомендуемые авторы»: classmates who write, the best first.
class RecommendedAuthorsNotifier
    extends AsyncNotifier<List<RecommendedAuthor>> {
  @override
  Future<List<RecommendedAuthor>> build() => _fetch();

  Future<List<RecommendedAuthor>> _fetch() => ref
      .read(feedApiProvider)
      .recommendations(limit: FeedApi.recommendationsLimit);

  /// Reads the block again; the authors on screen stay when it fails.
  Future<void> refresh() async {
    try {
      final authors = await _fetch();
      if (ref.mounted) state = AsyncData(authors);
    } catch (_) {
      // The block keeps what it shows.
    }
  }

  /// Follows an author: they leave the block at once (the server never
  /// suggests somebody who is followed) and the next best one takes the
  /// place. The posts of the new author belong to «Подписки», which is read
  /// again. Throws [ApiException] for the screen to show.
  Future<void> follow(int authorId) async {
    await ref.read(feedApiProvider).follow(authorId);
    if (!ref.mounted) return;
    final current = state.hasValue ? state.requireValue : null;
    if (current != null && !state.isLoading) {
      state = AsyncData(
        current.where((author) => author.id != authorId).toList(),
      );
    }
    ref.invalidate(feedProvider(FeedScope.following));
    unawaited(refresh());
  }
}

final recommendedAuthorsProvider =
    AsyncNotifierProvider.autoDispose<
      RecommendedAuthorsNotifier,
      List<RecommendedAuthor>
    >(RecommendedAuthorsNotifier.new, retry: _noRetry);
