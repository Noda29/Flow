import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/features/feed/application/feed_providers.dart';
import 'package:flow_mobile/features/feed/application/paged_items.dart';
import 'package:flow_mobile/features/feed/data/feed_api.dart';
import 'package:flow_mobile/features/feed/data/models/feed_post.dart';
import 'package:flow_mobile/features/feed/data/models/feed_scope.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';

import '../fake_feed_api.dart';

ProviderContainer _containerFor(FakeFeedApi api) => ProviderContainer.test(
  overrides: [
    feedApiProvider.overrideWithValue(api),
    authProvider.overrideWith(() => FakeAuth(studentUser())),
  ],
);

/// Keeps the (autoDispose) feed alive and waits for its first answer.
Future<PagedItems<FeedPost>> _load(
  ProviderContainer container, {
  FeedScope scope = FeedScope.all,
}) {
  container.listen(feedProvider(scope), (_, _) {});
  return container.read(feedProvider(scope).future);
}

PagedItems<FeedPost> _now(
  ProviderContainer container, [
  FeedScope scope = FeedScope.all,
]) => container.read(feedProvider(scope)).requireValue;

FeedNotifier _notifier(
  ProviderContainer container, [
  FeedScope scope = FeedScope.all,
]) => container.read(feedProvider(scope).notifier);

/// [count] posts of somebody else, newest (highest id) first.
List<FeedPost> _manyPosts(int count) => [
  for (var id = count; id >= 1; id--) postOf(id),
];

void main() {
  group('reading the feed', () {
    test('should_load_the_first_page_of_the_campus_feed', () async {
      final api = FakeFeedApi(posts: [postOf(3), postOf(2), postOf(1)]);
      final container = _containerFor(api);

      final page = await _load(container);

      expect(page.items.map((p) => p.id), [3, 2, 1]);
      expect(page.total, 3);
      expect(page.hasNext, isFalse);
      expect(api.feedCalls, [(scope: FeedScope.all, page: 0, size: 20)]);
    });

    test(
      'should_ask_for_the_posts_of_the_followed_authors_in_Podpiski',
      () async {
        final api = FakeFeedApi(
          posts: [
            postOf(3, authorId: FakeFeedApi.thirdId),
            myPostOf(2),
            postOf(1),
          ],
          followed: {FakeFeedApi.otherId},
        );
        final container = _containerFor(api);

        final page = await _load(container, scope: FeedScope.following);

        // Their own posts and the ones of the followed author, not the third's.
        expect(page.items.map((p) => p.id), [2, 1]);
        expect(api.feedCalls.single.scope, FeedScope.following);
      },
    );

    test('should_show_an_error_when_the_first_page_cannot_be_read', () async {
      final api = FakeFeedApi()
        ..failWith('feed', const ApiException(message: 'Нет связи'));
      final container = _containerFor(api);

      await expectLater(_load(container), throwsA(isA<ApiException>()));
    });
  });

  group('loadMore', () {
    test('should_append_the_next_page', () async {
      final api = FakeFeedApi(posts: _manyPosts(25));
      final container = _containerFor(api);
      final first = await _load(container);
      expect(first.items, hasLength(20));
      expect(first.hasNext, isTrue);

      await _notifier(container).loadMore();

      final page = _now(container);
      expect(page.items, hasLength(25));
      expect(page.items.first.id, 25);
      expect(page.items.last.id, 1);
      expect(page.page, 1);
      expect(page.hasNext, isFalse);
      expect(api.feedCalls.last, (scope: FeedScope.all, page: 1, size: 20));
    });

    test('should_do_nothing_when_everything_is_loaded', () async {
      final api = FakeFeedApi(posts: _manyPosts(5));
      final container = _containerFor(api);
      await _load(container);

      await _notifier(container).loadMore();

      expect(api.feedCalls, hasLength(1));
    });

    test('should_ignore_a_second_call_while_the_first_is_on_its_way', () async {
      final api = FakeFeedApi(posts: _manyPosts(25));
      final container = _containerFor(api);
      await _load(container);
      final gate = api.hold('feed');

      final first = _notifier(container).loadMore();
      final second = _notifier(container).loadMore();
      await pumpEventQueue();
      expect(_now(container).loadingMore, isTrue);
      gate.complete();
      await Future.wait([first, second]);

      expect(api.feedCalls, hasLength(2), reason: 'one first page, one next');
      expect(_now(container).items, hasLength(25));
      expect(_now(container).loadingMore, isFalse);
    });

    test(
      'should_keep_the_posts_and_say_why_when_the_next_page_fails',
      () async {
        final api = FakeFeedApi(posts: _manyPosts(25));
        final container = _containerFor(api);
        await _load(container);
        api.failWith('feed', const ApiException(message: 'Нет связи'));

        await _notifier(container).loadMore();

        var page = _now(container);
        expect(page.items, hasLength(20));
        expect(page.loadMoreError, 'Нет связи');
        expect(page.loadingMore, isFalse);

        api.stopFailing('feed');
        await _notifier(container).loadMore();

        page = _now(container);
        expect(page.items, hasLength(25));
        expect(page.loadMoreError, isNull);
      },
    );

    test(
      'should_not_show_a_post_twice_when_somebody_publishes_meanwhile',
      () async {
        final api = FakeFeedApi(posts: _manyPosts(25));
        final container = _containerFor(api);
        await _load(container);
        // The newest post pushes the 20th one onto the second page.
        api.publishAs(FakeFeedApi.thirdId, FakeFeedApi.thirdName, 'Свежий');

        await _notifier(container).loadMore();

        final ids = _now(container).items.map((p) => p.id).toList();
        expect(ids.toSet(), hasLength(ids.length), reason: 'no doubles');
        expect(ids, hasLength(25), reason: 'the new post is not here yet');
      },
    );
  });

  group('refresh', () {
    test(
      'should_read_the_first_page_again_and_forget_the_other_pages',
      () async {
        final api = FakeFeedApi(posts: _manyPosts(25));
        final container = _containerFor(api);
        await _load(container);
        await _notifier(container).loadMore();
        final fresh = api.publishAs(
          FakeFeedApi.thirdId,
          FakeFeedApi.thirdName,
          'Свежий',
        );

        final ok = await _notifier(container).refresh();

        expect(ok, isTrue);
        final page = _now(container);
        expect(page.items, hasLength(20));
        expect(page.items.first.id, fresh.id);
        expect(page.page, 0);
        expect(page.total, 26);
      },
    );

    test(
      'should_keep_the_list_and_say_so_when_the_server_does_not_answer',
      () async {
        final api = FakeFeedApi(posts: _manyPosts(3));
        final container = _containerFor(api);
        await _load(container);
        api.failWith('feed', const ApiException(message: 'Нет связи'));

        final ok = await _notifier(container).refresh();

        expect(ok, isFalse);
        expect(_now(container).items, hasLength(3));
      },
    );

    test('should_drop_a_next_page_that_was_on_its_way_when_it_ran', () async {
      final api = FakeFeedApi(posts: _manyPosts(25));
      final container = _containerFor(api);
      await _load(container);
      final gate = api.hold('feed');

      final more = _notifier(container).loadMore();
      final refreshed = _notifier(container).refresh();
      gate.complete();
      await Future.wait([more, refreshed]);

      expect(_now(container).items, hasLength(20));
      expect(_now(container).page, 0);
      expect(_now(container).loadingMore, isFalse);
    });
  });

  group('toggleLike', () {
    test('should_show_the_like_at_once_and_tell_the_server', () async {
      final api = FakeFeedApi(posts: [postOf(1, likes: 2)]);
      final container = _containerFor(api);
      await _load(container);
      final gate = api.hold('like');

      final done = _notifier(container).toggleLike(1);
      await pumpEventQueue();

      var post = _now(container).items.single;
      expect(post.likedByMe, isTrue, reason: 'before the server answers');
      expect(post.likes, 3);

      gate.complete();
      await done;

      post = _now(container).items.single;
      expect(post.likedByMe, isTrue);
      expect(post.likes, 3);
      expect(api.likedPosts, [1]);
    });

    test('should_take_a_like_back', () async {
      final api = FakeFeedApi(posts: [postOf(1, likes: 3, likedByMe: true)]);
      final container = _containerFor(api);
      await _load(container);

      await _notifier(container).toggleLike(1);

      final post = _now(container).items.single;
      expect(post.likedByMe, isFalse);
      expect(post.likes, 2);
      expect(api.unlikedPosts, [1]);
      expect(api.likedPosts, isEmpty);
    });

    test(
      'should_put_the_heart_back_and_throw_when_the_server_refuses',
      () async {
        final api = FakeFeedApi(posts: [postOf(1, likes: 2)])
          ..failWith(
            'like',
            const ApiException(message: 'Пост 1 не найден', statusCode: 404),
          );
        final container = _containerFor(api);
        await _load(container);

        await expectLater(
          _notifier(container).toggleLike(1),
          throwsA(isA<ApiException>()),
        );

        final post = _now(container).items.single;
        expect(post.likedByMe, isFalse);
        expect(post.likes, 2);
      },
    );

    test('should_put_a_taken_back_like_back_when_the_server_refuses', () async {
      final api = FakeFeedApi(posts: [postOf(1, likes: 2, likedByMe: true)])
        ..failWith('unlike', const ApiException(message: 'Нет связи'));
      final container = _containerFor(api);
      await _load(container);

      await expectLater(
        _notifier(container).toggleLike(1),
        throwsA(isA<ApiException>()),
      );

      final post = _now(container).items.single;
      expect(post.likedByMe, isTrue);
      expect(post.likes, 2);
    });

    test('should_ignore_a_second_tap_while_the_first_is_on_its_way', () async {
      final api = FakeFeedApi(posts: [postOf(1)]);
      final container = _containerFor(api);
      await _load(container);
      final gate = api.hold('like');

      final first = _notifier(container).toggleLike(1);
      final second = _notifier(container).toggleLike(1);
      gate.complete();
      await Future.wait([first, second]);

      expect(api.likedPosts, [1], reason: 'one call, not a like and an unlike');
      expect(api.unlikedPosts, isEmpty);
      expect(_now(container).items.single.likes, 1);
    });

    test('should_never_show_less_than_no_likes', () async {
      final api = FakeFeedApi(posts: [postOf(1, likedByMe: true)]);
      final container = _containerFor(api);
      await _load(container);

      await _notifier(container).toggleLike(1);

      expect(_now(container).items.single.likes, 0);
    });

    test('should_do_nothing_for_a_post_that_is_not_on_the_list', () async {
      final api = FakeFeedApi(posts: [postOf(1)]);
      final container = _containerFor(api);
      await _load(container);

      await _notifier(container).toggleLike(99);

      expect(api.likedPosts, isEmpty);
    });
  });

  group('deletePost', () {
    test('should_delete_the_post_and_take_it_off_the_list', () async {
      final api = FakeFeedApi(posts: [postOf(3), myPostOf(2), postOf(1)]);
      final container = _containerFor(api);
      await _load(container);

      await _notifier(container).deletePost(2);

      final page = _now(container);
      expect(page.items.map((p) => p.id), [3, 1]);
      expect(page.total, 2);
      expect(api.deletedPosts, [2]);
    });

    test('should_count_a_post_that_is_gone_already_as_deleted', () async {
      final api = FakeFeedApi(posts: [myPostOf(2), postOf(1)]);
      final container = _containerFor(api);
      await _load(container);
      api.dropPost(2);

      await _notifier(container).deletePost(2);

      expect(_now(container).items.map((p) => p.id), [1]);
    });

    test('should_keep_the_post_and_throw_when_the_server_refuses', () async {
      final api = FakeFeedApi(posts: [postOf(1)]);
      final container = _containerFor(api);
      await _load(container);

      await expectLater(
        _notifier(container).deletePost(1),
        throwsA(isA<ApiException>().having((e) => e.statusCode, 'status', 403)),
      );

      expect(_now(container).items.map((p) => p.id), [1]);
    });

    test('should_read_the_pages_again_so_that_no_post_is_skipped', () async {
      // 25 posts (ids 25..1), the student's own is id 22. Page 0 holds the
      // first 20 (ids 25..6); when the post is deleted the 21st (id 5) moves
      // onto it, and without reading it again it would be skipped.
      final api = FakeFeedApi(
        posts: [
          for (var id = 25; id >= 1; id--)
            if (id == 22) myPostOf(id) else postOf(id),
        ],
      );
      final container = _containerFor(api);
      await _load(container);

      await _notifier(container).deletePost(22);
      await pumpEventQueue();

      var ids = _now(container).items.map((p) => p.id).toList();
      expect(ids, hasLength(20));
      expect(ids, isNot(contains(22)));
      expect(ids.last, 5, reason: 'the 21st post moved into the first page');

      await _notifier(container).loadMore();
      ids = _now(container).items.map((p) => p.id).toList();
      expect(ids, hasLength(24));
      expect(ids.toSet(), hasLength(24));
      expect(ids.last, 1);
    });
  });

  group('setCommentCount', () {
    test('should_show_the_number_the_comments_panel_knows', () async {
      final api = FakeFeedApi(posts: [postOf(1, comments: 1), postOf(2)]);
      final container = _containerFor(api);
      await _load(container);

      _notifier(container).setCommentCount(1, 4);

      expect(_now(container).items.map((p) => p.comments), [4, 0]);
    });

    test('should_ignore_a_post_that_is_not_on_the_list', () async {
      final api = FakeFeedApi(posts: [postOf(1)]);
      final container = _containerFor(api);
      final before = await _load(container);

      _notifier(container).setCommentCount(9, 4);

      expect(identical(_now(container), before), isTrue);
    });
  });

  group('publish', () {
    test(
      'should_publish_and_start_the_feed_again_with_the_new_post_on_top',
      () async {
        final api = FakeFeedApi(posts: _manyPosts(25));
        final container = _containerFor(api);
        await _load(container);
        await _notifier(container).loadMore();

        await container.read(feedActionsProvider).publish('Мой первый пост');
        final page = await container.read(feedProvider(FeedScope.all).future);

        expect(api.published, ['Мой первый пост']);
        expect(page.items.first.body, 'Мой первый пост');
        expect(page.items, hasLength(20), reason: 'from the first page again');
      },
    );

    test(
      'should_throw_and_leave_the_feed_alone_when_the_server_refuses',
      () async {
        final api = FakeFeedApi(posts: _manyPosts(3))
          ..failWith(
            'publish',
            const ApiException(message: 'Проверьте заполнение полей'),
          );
        final container = _containerFor(api);
        final before = await _load(container);

        await expectLater(
          container.read(feedActionsProvider).publish('Текст'),
          throwsA(isA<ApiException>()),
        );

        expect(identical(_now(container), before), isTrue);
        expect(api.feedCalls, hasLength(1));
      },
    );
  });

  group('scope and user', () {
    test('should_start_with_the_campus_feed_and_switch_to_Podpiski', () {
      final container = _containerFor(FakeFeedApi());
      container.listen(feedScopeProvider, (_, _) {});

      expect(container.read(feedScopeProvider), FeedScope.all);

      container.read(feedScopeProvider.notifier).select(FeedScope.following);

      expect(container.read(feedScopeProvider), FeedScope.following);
    });

    test('should_know_the_id_of_the_signed_in_student', () {
      final container = _containerFor(FakeFeedApi());
      container.listen(currentUserIdProvider, (_, _) {});

      expect(container.read(currentUserIdProvider), FakeFeedApi.myId);
    });
  });
}
