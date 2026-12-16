import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/features/feed/application/comments_providers.dart';
import 'package:flow_mobile/features/feed/application/feed_providers.dart';
import 'package:flow_mobile/features/feed/application/paged_items.dart';
import 'package:flow_mobile/features/feed/application/recommendations_providers.dart';
import 'package:flow_mobile/features/feed/data/feed_api.dart';
import 'package:flow_mobile/features/feed/data/models/feed_scope.dart';
import 'package:flow_mobile/features/feed/data/models/post_comment.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';

import '../fake_feed_api.dart';

ProviderContainer _containerFor(FakeFeedApi api) => ProviderContainer.test(
  overrides: [
    feedApiProvider.overrideWithValue(api),
    authProvider.overrideWith(() => FakeAuth(studentUser())),
  ],
);

Future<PagedItems<PostComment>> _load(
  ProviderContainer container, [
  int postId = 1,
]) {
  container.listen(commentsProvider(postId), (_, _) {});
  return container.read(commentsProvider(postId).future);
}

PagedItems<PostComment> _now(ProviderContainer container, [int postId = 1]) =>
    container.read(commentsProvider(postId)).requireValue;

CommentsNotifier _notifier(ProviderContainer container, [int postId = 1]) =>
    container.read(commentsProvider(postId).notifier);

/// [count] comments of somebody else under post 1, the oldest first.
List<PostComment> _many(int count) => [
  for (var id = 1; id <= count; id++) commentOf(id),
];

void main() {
  group('reading the comments', () {
    test('should_load_the_first_page_of_comments_of_the_post', () async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 3)],
        comments: {1: _many(3)},
      );
      final container = _containerFor(api);

      final page = await _load(container);

      expect(page.items.map((c) => c.id), [1, 2, 3]);
      expect(page.total, 3);
      expect(api.commentCalls, [(postId: 1, page: 0, size: 50)]);
    });

    test('should_load_more_when_the_post_has_more_than_a_page', () async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 55)],
        comments: {1: _many(55)},
      );
      final container = _containerFor(api);
      final first = await _load(container);
      expect(first.items, hasLength(50));
      expect(first.hasNext, isTrue);

      await _notifier(container).loadMore();

      final page = _now(container);
      expect(page.items, hasLength(55));
      expect(page.items.last.id, 55);
      expect(page.hasNext, isFalse);
    });

    test('should_fail_when_the_post_is_gone', () async {
      final container = _containerFor(FakeFeedApi());

      await expectLater(
        _load(container, 9),
        throwsA(isA<ApiException>().having((e) => e.isNotFound, 'nf', isTrue)),
      );
    });
  });

  group('add', () {
    test(
      'should_show_the_comment_at_the_end_when_the_list_is_loaded_to_its_end',
      () async {
        final api = FakeFeedApi(
          posts: [postOf(1, comments: 2)],
          comments: {1: _many(2)},
        );
        final container = _containerFor(api);
        await _load(container);

        await _notifier(container).add('Согласен');

        final page = _now(container);
        expect(page.items.map((c) => c.body).last, 'Согласен');
        expect(page.items.last.authorId, FakeFeedApi.myId);
        expect(page.total, 3);
        expect(page.hasNext, isFalse);
        expect(api.addedComments, [(postId: 1, text: 'Согласен')]);
      },
    );

    test(
      'should_only_count_the_comment_when_more_pages_are_not_loaded_yet',
      () async {
        final api = FakeFeedApi(
          posts: [postOf(1, comments: 55)],
          comments: {1: _many(55)},
        );
        final container = _containerFor(api);
        await _load(container);

        await _notifier(container).add('Новый');

        var page = _now(container);
        expect(page.items, hasLength(50), reason: 'it belongs after the 55th');
        expect(page.total, 56);
        expect(page.hasNext, isTrue);

        await _notifier(container).loadMore();
        page = _now(container);
        expect(page.items, hasLength(56));
        expect(page.items.last.body, 'Новый');
      },
    );

    test('should_throw_and_keep_the_list_when_the_server_refuses', () async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 1)],
        comments: {1: _many(1)},
      )..failWith('addComment', const ApiException(message: 'Нет связи'));
      final container = _containerFor(api);
      final before = await _load(container);

      await expectLater(
        _notifier(container).add('Текст'),
        throwsA(isA<ApiException>()),
      );

      expect(identical(_now(container), before), isTrue);
    });
  });

  group('remove', () {
    test('should_delete_the_comment_and_take_it_off_the_list', () async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 3)],
        comments: {
          1: [
            commentOf(1),
            commentOf(2, authorId: FakeFeedApi.myId, authorName: 'Я'),
            commentOf(3),
          ],
        },
      );
      final container = _containerFor(api);
      await _load(container);

      await _notifier(container).remove(2);

      final page = _now(container);
      expect(page.items.map((c) => c.id), [1, 3]);
      expect(page.total, 2);
      expect(api.deletedComments, [2]);
    });

    test(
      'should_let_the_author_of_the_post_delete_a_comment_of_somebody_else',
      () async {
        final api = FakeFeedApi(
          posts: [myPostOf(1, comments: 1)],
          comments: {1: _many(1)},
        );
        final container = _containerFor(api);
        await _load(container);

        await _notifier(container).remove(1);

        expect(_now(container).items, isEmpty);
      },
    );

    test('should_throw_when_the_student_is_neither_author', () async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 1)],
        comments: {1: _many(1)},
      );
      final container = _containerFor(api);
      await _load(container);

      await expectLater(
        _notifier(container).remove(1),
        throwsA(isA<ApiException>().having((e) => e.statusCode, 'status', 403)),
      );

      expect(_now(container).items, hasLength(1));
    });

    test('should_count_a_comment_that_is_gone_already_as_deleted', () async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 1)],
        comments: {1: _many(1)},
      );
      final container = _containerFor(api);
      await _load(container);
      api.failWith(
        'deleteComment',
        const ApiException(message: 'Комментарий не найден', statusCode: 404),
      );

      await _notifier(container).remove(1);

      expect(_now(container).items, isEmpty);
    });

    test('should_read_the_pages_again_so_that_no_comment_is_skipped', () async {
      // 55 comments, the student's own is the 2nd. After it is deleted the
      // 51st moves onto the first page, which the next page would skip.
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 55)],
        comments: {
          1: [
            for (var id = 1; id <= 55; id++)
              if (id == 2)
                commentOf(id, authorId: FakeFeedApi.myId, authorName: 'Я')
              else
                commentOf(id),
          ],
        },
      );
      final container = _containerFor(api);
      await _load(container);

      await _notifier(container).remove(2);
      await pumpEventQueue();

      var ids = _now(container).items.map((c) => c.id).toList();
      expect(ids, hasLength(50));
      expect(ids.last, 51, reason: 'the 51st moved into the first page');

      await _notifier(container).loadMore();
      ids = _now(container).items.map((c) => c.id).toList();
      expect(ids, hasLength(54));
      expect(ids.last, 55);
    });
  });

  group('recommended authors', () {
    test('should_load_the_first_five_classmates', () async {
      final api = FakeFeedApi(authors: [authorOf(9), authorOf(10)]);
      final container = _containerFor(api);
      container.listen(recommendedAuthorsProvider, (_, _) {});

      final authors = await container.read(recommendedAuthorsProvider.future);

      expect(authors.map((a) => a.id), [9, 10]);
      expect(api.recommendationCalls, 1);
    });

    test(
      'should_follow_take_the_author_off_the_block_and_read_the_block_again',
      () async {
        final api = FakeFeedApi(authors: [authorOf(9), authorOf(10)]);
        final container = _containerFor(api);
        container.listen(recommendedAuthorsProvider, (_, _) {});
        await container.read(recommendedAuthorsProvider.future);
        final gate = api.hold('recommendations');

        final done = container
            .read(recommendedAuthorsProvider.notifier)
            .follow(9);
        await pumpEventQueue();

        expect(api.followedAuthors, [9]);
        expect(
          container
              .read(recommendedAuthorsProvider)
              .requireValue
              .map((a) => a.id),
          [10],
          reason: 'at once, before the block is read again',
        );
        gate.complete();
        await done;
        await pumpEventQueue();

        expect(api.recommendationCalls, 2);
        expect(
          container
              .read(recommendedAuthorsProvider)
              .requireValue
              .map((a) => a.id),
          [10],
        );
      },
    );

    test('should_read_Podpiski_again_after_following', () async {
      final api = FakeFeedApi(
        posts: [postOf(1, authorId: 9, authorName: 'Автор 9')],
        authors: [authorOf(9)],
      );
      final container = _containerFor(api);
      container.listen(recommendedAuthorsProvider, (_, _) {});
      container.listen(feedProvider(FeedScope.following), (_, _) {});
      await container.read(recommendedAuthorsProvider.future);
      var following = await container.read(
        feedProvider(FeedScope.following).future,
      );
      expect(following.items, isEmpty);

      await container.read(recommendedAuthorsProvider.notifier).follow(9);
      following = await container.read(
        feedProvider(FeedScope.following).future,
      );

      expect(following.items.map((p) => p.id), [1]);
    });

    test('should_throw_and_keep_the_block_when_following_fails', () async {
      final api = FakeFeedApi(authors: [authorOf(9)])
        ..failWith('follow', const ApiException(message: 'Нет связи'));
      final container = _containerFor(api);
      container.listen(recommendedAuthorsProvider, (_, _) {});
      await container.read(recommendedAuthorsProvider.future);

      await expectLater(
        container.read(recommendedAuthorsProvider.notifier).follow(9),
        throwsA(isA<ApiException>()),
      );

      expect(
        container
            .read(recommendedAuthorsProvider)
            .requireValue
            .map((a) => a.id),
        [9],
      );
    });

    test(
      'should_keep_the_authors_when_reading_the_block_again_fails',
      () async {
        final api = FakeFeedApi(authors: [authorOf(9)]);
        final container = _containerFor(api);
        container.listen(recommendedAuthorsProvider, (_, _) {});
        await container.read(recommendedAuthorsProvider.future);
        api.failWith(
          'recommendations',
          const ApiException(message: 'Нет связи'),
        );

        await container.read(recommendedAuthorsProvider.notifier).refresh();

        expect(
          container
              .read(recommendedAuthorsProvider)
              .requireValue
              .map((a) => a.id),
          [9],
        );
      },
    );
  });
}
