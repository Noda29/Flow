import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/features/feed/data/models/feed_post.dart';
import 'package:flow_mobile/features/feed/data/models/feed_scope.dart';
import 'package:flow_mobile/features/feed/presentation/feed_screen.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/confirm_delete_dialog.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/feed_scope_bar.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/post_card.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/recommended_authors.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_feed_api.dart';
import '../feed_test_harness.dart';

void main() {
  useRussianLocale();

  Finder post(int id) => find.byKey(PostCard.keyOf(id));

  Finder inPost(int id, Finder finder) =>
      find.descendant(of: post(id), matching: finder);

  /// Scrolls to the end of the list, above the «Написать» button.
  Future<void> scrollToLoadMore(WidgetTester tester) async {
    await tester.scrollUntilVisible(
      find.byKey(FeedScreen.loadMoreKey),
      400,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.drag(find.byType(Scrollable).first, const Offset(0, -300));
    await tester.pump();
  }

  group('list', () {
    testWidgets('should_show_a_skeleton_while_the_feed_loads', (tester) async {
      final api = FakeFeedApi(posts: [postOf(1)]);
      final gate = api.hold('feed');

      await pumpFeed(tester, api);

      expect(find.bySemanticsLabel('Загрузка'), findsOneWidget);
      expect(find.byType(PostCard), findsNothing);
      gate.complete();
      await settle(tester);
      expect(find.byType(PostCard), findsOneWidget);
    });

    testWidgets('should_show_the_posts_with_author_time_text_and_numbers', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [
          postOf(
            2,
            body: 'Завтра пара переносится',
            likes: 12,
            comments: 3,
            createdAt: todayAt(9, 5),
          ),
          myPostOf(1, body: 'Сдал курсовую'),
        ],
      );

      await pumpFeed(tester, api);

      expect(find.text('Лента'), findsOneWidget);
      expect(inPost(2, find.text(FakeFeedApi.otherName)), findsOneWidget);
      expect(inPost(2, find.text('сегодня, 09:05')), findsOneWidget);
      expect(inPost(2, find.text('Завтра пара переносится')), findsOneWidget);
      expect(inPost(2, find.text('12')), findsOneWidget);
      expect(inPost(2, find.text('3')), findsOneWidget);
      expect(inPost(1, find.text('Сдал курсовую')), findsOneWidget);
      expect(inPost(1, find.text(FakeFeedApi.myName)), findsOneWidget);
    });

    testWidgets('should_show_who_wrote_it_with_initials_in_the_avatar', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [postOf(1)]);

      await pumpFeed(tester, api);

      expect(inPost(1, find.text('АМ')), findsOneWidget);
    });

    testWidgets('should_say_so_when_there_are_no_posts', (tester) async {
      await pumpFeed(tester, FakeFeedApi());

      expect(find.byKey(FeedScreen.emptyKey), findsOneWidget);
      expect(find.text('Постов пока нет'), findsOneWidget);
      expect(find.text('Опубликуйте первый пост.'), findsOneWidget);
    });

    testWidgets('should_show_the_error_with_retry_when_the_feed_fails', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [postOf(1)])
        ..failWith('feed', const ApiException(message: 'Нет связи с сервером'));
      await pumpFeed(tester, api);

      expect(find.text('Нет связи с сервером'), findsOneWidget);
      expect(find.byType(PostCard), findsNothing);

      api.stopFailing('feed');
      await tester.tap(find.text('Повторить'));
      await settle(tester);

      expect(find.byType(PostCard), findsOneWidget);
    });

    testWidgets('should_not_overflow_a_360_px_phone_with_long_names_and_text', (
      tester,
    ) async {
      final longWord = 'Сверхдлинноеслово' * 8;
      final api = FakeFeedApi(
        posts: [
          postOf(
            1,
            authorName: 'Мамытова-Абдрахманова Айгерим Нурлановна',
            body: '$longWord ${'очень длинный текст поста ' * 20}',
            likes: 123456,
            comments: 98765,
            createdAt: DateTime(2025, 5, 20, 8, 0),
          ),
          myPostOf(2, body: 'коротко'),
        ],
        authors: [
          authorOf(9, 'Мамытова-Абдрахманова Айгерим Нурлановна'),
          authorOf(10, 'Ли'),
        ],
      );

      await pumpFeed(tester, api);

      expect(tester.takeException(), isNull);
      expect(post(1), findsOneWidget);
    });
  });

  group('scopes', () {
    testWidgets('should_start_with_the_campus_feed_and_switch_to_Podpiski', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [
          postOf(2, body: 'Чужой пост'),
          myPostOf(1, body: 'Мой пост'),
        ],
      );
      await pumpFeed(tester, api);
      expect(api.feedCalls.single.scope, FeedScope.all);
      expect(find.text('Чужой пост'), findsOneWidget);

      await tester.tap(find.byKey(FeedScopeBar.keyOf(FeedScope.following)));
      await settle(tester);

      expect(api.feedCalls.last.scope, FeedScope.following);
      expect(find.text('Мой пост'), findsOneWidget);
      expect(find.text('Чужой пост'), findsNothing);
    });

    testWidgets(
      'should_say_that_Podpiski_are_quiet_and_keep_the_authors_block',
      (tester) async {
        final api = FakeFeedApi(
          posts: [postOf(1)],
          authors: [authorOf(9, 'Нурлан Токтогулов')],
        );
        await pumpFeed(tester, api);

        await tester.tap(find.byKey(FeedScopeBar.keyOf(FeedScope.following)));
        await settle(tester);

        expect(find.text('В подписках пока тихо'), findsOneWidget);
        expect(
          find.text('Подпишитесь на авторов или откройте «Все».'),
          findsOneWidget,
        );
        expect(find.byKey(RecommendedAuthors.blockKey), findsOneWidget);
      },
    );

    testWidgets('should_start_the_other_feed_from_its_first_post', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [for (var id = 15; id >= 1; id--) myPostOf(id)],
      );
      await pumpFeed(tester, api);
      await tester.drag(find.byType(Scrollable).first, const Offset(0, -1200));
      await tester.pump();
      expect(post(15), findsNothing, reason: 'scrolled away');

      await tester.tap(find.byKey(FeedScopeBar.keyOf(FeedScope.following)));
      await settle(tester);

      expect(post(15), findsOneWidget);
    });

    testWidgets('should_go_back_to_the_campus_feed', (tester) async {
      final api = FakeFeedApi(posts: [postOf(1, body: 'Чужой пост')]);
      await pumpFeed(tester, api);
      await tester.tap(find.byKey(FeedScopeBar.keyOf(FeedScope.following)));
      await settle(tester);
      expect(find.text('Чужой пост'), findsNothing);

      await tester.tap(find.byKey(FeedScopeBar.keyOf(FeedScope.all)));
      await settle(tester);

      expect(find.text('Чужой пост'), findsOneWidget);
    });
  });

  group('load more and refresh', () {
    List<FeedPost> manyPosts(int count) => [
      for (var id = count; id >= 1; id--) postOf(id, body: 'Пост номер $id'),
    ];

    testWidgets('should_append_the_next_page_under_Pokazat_eshche', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: manyPosts(25));
      await pumpFeed(tester, api);
      await scrollToLoadMore(tester);
      expect(find.text('Показать ещё'), findsOneWidget);

      await tester.tap(find.byKey(FeedScreen.loadMoreKey));
      await settle(tester);

      expect(api.feedCalls.last.page, 1);
      await tester.scrollUntilVisible(
        post(1),
        400,
        scrollable: find.byType(Scrollable).first,
      );
      expect(post(1), findsOneWidget);
      expect(find.byKey(FeedScreen.loadMoreKey), findsNothing);
    });

    testWidgets(
      'should_show_the_reason_and_Povtorit_when_the_next_page_fails',
      (tester) async {
        final api = FakeFeedApi(posts: manyPosts(25));
        await pumpFeed(tester, api);
        await scrollToLoadMore(tester);
        api.failWith('feed', const ApiException(message: 'Нет связи'));

        await tester.tap(find.byKey(FeedScreen.loadMoreKey));
        await settle(tester);

        expect(find.text('Нет связи'), findsOneWidget);
        expect(find.text('Повторить'), findsOneWidget);
        expect(find.byType(PostCard), findsWidgets, reason: 'the posts stay');
      },
    );

    testWidgets('should_read_the_feed_again_on_pull_to_refresh', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [postOf(1, body: 'Старый пост')]);
      await pumpFeed(tester, api);
      api.publishAs(FakeFeedApi.thirdId, FakeFeedApi.thirdName, 'Свежий пост');

      await tester.fling(
        find.byType(ListView).first,
        const Offset(0, 400),
        1000,
      );
      await tester.pump();
      await tester.pump(const Duration(seconds: 1));
      await settle(tester);

      expect(find.text('Свежий пост'), findsOneWidget);
      expect(find.text('Старый пост'), findsOneWidget);
    });

    testWidgets('should_say_when_pull_to_refresh_fails_and_keep_the_posts', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [postOf(1, body: 'Старый пост')]);
      await pumpFeed(tester, api);
      api.failWith('feed', const ApiException(message: 'Нет связи'));

      await tester.fling(
        find.byType(ListView).first,
        const Offset(0, 400),
        1000,
      );
      await tester.pump();
      await tester.pump(const Duration(seconds: 1));
      await settle(tester);

      expect(find.text('Не удалось обновить ленту'), findsOneWidget);
      expect(find.text('Старый пост'), findsOneWidget);
    });
  });

  group('likes', () {
    testWidgets('should_fill_the_heart_and_add_one_at_once', (tester) async {
      final api = FakeFeedApi(posts: [postOf(1, likes: 2)]);
      await pumpFeed(tester, api);
      final gate = api.hold('like');

      await tester.tap(find.byKey(PostCard.likeKeyOf(1)));
      await tester.pump();

      expect(inPost(1, find.byIcon(Icons.favorite)), findsOneWidget);
      expect(inPost(1, find.text('3')), findsOneWidget);
      expect(api.likedPosts, [1]);

      gate.complete();
      await settle(tester);
      expect(inPost(1, find.text('3')), findsOneWidget);
    });

    testWidgets('should_take_the_like_back_on_a_second_tap', (tester) async {
      final api = FakeFeedApi(posts: [postOf(1, likes: 3, likedByMe: true)]);
      await pumpFeed(tester, api);
      expect(inPost(1, find.byIcon(Icons.favorite)), findsOneWidget);

      await tester.tap(find.byKey(PostCard.likeKeyOf(1)));
      await settle(tester);

      expect(inPost(1, find.byIcon(Icons.favorite_border)), findsOneWidget);
      expect(inPost(1, find.text('2')), findsOneWidget);
      expect(api.unlikedPosts, [1]);
    });

    testWidgets('should_say_what_the_button_does', (tester) async {
      final api = FakeFeedApi(posts: [postOf(2, likedByMe: true), postOf(1)]);
      await pumpFeed(tester, api);

      // Not find.byTooltip: it knows the Tooltip of flutter/material, and
      // this one gives nothing to screen readers (the button names itself).
      Finder tooltip(String message) => find.byWidgetPredicate(
        (widget) => widget is Tooltip && widget.message == message,
      );
      expect(inPost(1, tooltip('Поставить лайк')), findsOneWidget);
      expect(inPost(2, tooltip('Убрать лайк')), findsOneWidget);
    });

    testWidgets(
      'should_read_what_the_buttons_do_and_count_to_a_screen_reader',
      (tester) async {
        final semantics = tester.ensureSemantics();
        final api = FakeFeedApi(
          posts: [
            postOf(2, likes: 3, likedByMe: true),
            postOf(1, likes: 2, comments: 5),
          ],
        );
        await pumpFeed(tester, api);

        // Not a bare «2»: what pressing does, and what the number counts.
        for (final (id, label) in [
          (1, 'Поставить лайк. Лайков: 2'),
          (2, 'Убрать лайк. Лайков: 3'),
          (1, 'Комментарии: 5'),
        ]) {
          final button = inPost(id, find.bySemanticsLabel(label));
          expect(button, findsOneWidget, reason: label);
          expect(
            tester.getSemantics(button),
            isSemantics(isButton: true, hasTapAction: true),
          );
        }
        semantics.dispose();
      },
    );

    testWidgets(
      'should_put_the_heart_back_and_say_why_when_the_server_refuses',
      (tester) async {
        final api = FakeFeedApi(posts: [postOf(1, likes: 2)])
          ..failWith(
            'like',
            const ApiException(message: 'Пост 1 не найден', statusCode: 404),
          );
        await pumpFeed(tester, api);

        await tester.tap(find.byKey(PostCard.likeKeyOf(1)));
        await settle(tester);

        expect(inPost(1, find.byIcon(Icons.favorite_border)), findsOneWidget);
        expect(inPost(1, find.text('2')), findsOneWidget);
        expect(find.text('Пост 1 не найден'), findsOneWidget);
      },
    );
  });

  group('messages', () {
    testWidgets('should_not_cover_the_write_button_inside_the_app_tabs', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [postOf(1, likes: 2)])
        ..failWith(
          'like',
          const ApiException(message: 'Пост 1 не найден', statusCode: 404),
        );
      // As in the app: the Scaffold of the tabs holds the feed's Scaffold.
      await pumpFeed(
        tester,
        api,
        home: const Scaffold(
          body: FeedScreen(),
          bottomNavigationBar: SizedBox(height: 80),
        ),
      );

      await tester.tap(find.byKey(PostCard.likeKeyOf(1)));
      await settle(tester);
      await tester.pump(const Duration(seconds: 1)); // the message slides in

      expect(find.text('Пост 1 не найден'), findsOneWidget);
      final message = tester.getRect(find.byType(SnackBar));
      final button = tester.getRect(find.byKey(FeedScreen.composeButton));
      expect(message.overlaps(button), isFalse);
    });
  });

  group('deleting a post', () {
    testWidgets('should_offer_the_trash_only_on_the_own_posts', (tester) async {
      final api = FakeFeedApi(posts: [postOf(2), myPostOf(1)]);
      await pumpFeed(tester, api);

      expect(find.byKey(PostCard.deleteKeyOf(1)), findsOneWidget);
      expect(find.byKey(PostCard.deleteKeyOf(2)), findsNothing);
    });

    testWidgets('should_ask_first_and_delete_after_the_confirmation', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [
          postOf(2),
          myPostOf(1, body: 'Мой пост'),
        ],
      );
      await pumpFeed(tester, api);

      await tester.tap(find.byKey(PostCard.deleteKeyOf(1)));
      await transition(tester);

      expect(find.text('Удалить пост?'), findsOneWidget);
      expect(api.deletedPosts, isEmpty);

      await tester.tap(find.byKey(confirmDeleteButton));
      await transition(tester);

      expect(api.deletedPosts, [1]);
      expect(find.text('Мой пост'), findsNothing);
      expect(post(2), findsOneWidget);
      expect(find.text('Пост удалён'), findsOneWidget);
    });

    testWidgets('should_keep_the_post_when_the_student_cancels', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [myPostOf(1, body: 'Мой пост')]);
      await pumpFeed(tester, api);

      await tester.tap(find.byKey(PostCard.deleteKeyOf(1)));
      await transition(tester);
      await tester.tap(find.text('Отмена'));
      await transition(tester);

      expect(api.deletedPosts, isEmpty);
      expect(find.text('Мой пост'), findsOneWidget);
    });

    testWidgets('should_keep_the_post_and_say_why_when_the_server_refuses', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [myPostOf(1, body: 'Мой пост')])
        ..failWith('deletePost', const ApiException(message: 'Нет связи'));
      await pumpFeed(tester, api);

      await tester.tap(find.byKey(PostCard.deleteKeyOf(1)));
      await transition(tester);
      await tester.tap(find.byKey(confirmDeleteButton));
      await transition(tester);

      expect(find.text('Мой пост'), findsOneWidget);
      expect(find.text('Нет связи'), findsOneWidget);
    });
  });
}
