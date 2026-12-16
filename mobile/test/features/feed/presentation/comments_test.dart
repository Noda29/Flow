import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/comment_composer.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/comment_tile.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/comments_section.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/confirm_delete_dialog.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/post_card.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_feed_api.dart';
import '../feed_test_harness.dart';

void main() {
  useRussianLocale();

  Finder post(int id) => find.byKey(PostCard.keyOf(id));

  Future<void> openComments(WidgetTester tester, int postId) async {
    await tester.tap(find.byKey(PostCard.commentsKeyOf(postId)));
    await settle(tester);
  }

  testWidgets('should_not_ask_for_the_comments_until_the_panel_is_opened', (
    tester,
  ) async {
    final api = FakeFeedApi(
      posts: [postOf(1, comments: 2)],
      comments: {
        1: [commentOf(1), commentOf(2)],
      },
    );

    await pumpFeed(tester, api);

    expect(api.commentCalls, isEmpty);
    expect(find.byType(CommentTile), findsNothing);
  });

  testWidgets('should_show_the_comments_oldest_first_under_the_post', (
    tester,
  ) async {
    final api = FakeFeedApi(
      posts: [postOf(1, comments: 2)],
      comments: {
        1: [
          commentOf(1, body: 'Первый', authorName: 'Нурлан Токтогулов'),
          commentOf(2, body: 'Второй', createdAt: todayAt(11, 45)),
        ],
      },
    );
    await pumpFeed(tester, api);

    await openComments(tester, 1);

    expect(api.commentCalls, [(postId: 1, page: 0, size: 50)]);
    expect(find.text('Первый'), findsOneWidget);
    expect(find.text('Второй'), findsOneWidget);
    expect(
      tester.getTopLeft(find.text('Первый')).dy,
      lessThan(tester.getTopLeft(find.text('Второй')).dy),
    );
    expect(
      find.textContaining('Нурлан Токтогулов', findRichText: true),
      findsOneWidget,
    );
    expect(
      find.textContaining('сегодня, 11:45', findRichText: true),
      findsOneWidget,
    );
  });

  testWidgets('should_show_a_skeleton_while_the_comments_load', (tester) async {
    final api = FakeFeedApi(posts: [postOf(1, comments: 1)]);
    final gate = api.hold('comments');
    await pumpFeed(tester, api);

    await tester.tap(find.byKey(PostCard.commentsKeyOf(1)));
    await tester.pump();
    await tester.pump();

    expect(
      find.descendant(of: post(1), matching: find.byType(Skeleton)),
      findsWidgets,
    );
    expect(find.byKey(CommentComposer.fieldKey(1)), findsNothing);
    gate.complete();
    await settle(tester);
    expect(find.byKey(CommentComposer.fieldKey(1)), findsOneWidget);
  });

  testWidgets('should_say_there_are_no_comments_and_offer_the_field', (
    tester,
  ) async {
    final api = FakeFeedApi(posts: [postOf(1)]);
    await pumpFeed(tester, api);

    await openComments(tester, 1);

    expect(find.text('Комментариев пока нет'), findsOneWidget);
    expect(find.byKey(CommentComposer.fieldKey(1)), findsOneWidget);
  });

  testWidgets(
    'should_close_the_panel_on_a_second_tap_and_read_it_again_later',
    (tester) async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 1)],
        comments: {
          1: [commentOf(1, body: 'Привет')],
        },
      );
      await pumpFeed(tester, api);
      await openComments(tester, 1);
      expect(find.text('Привет'), findsOneWidget);

      await tester.tap(find.byKey(PostCard.commentsKeyOf(1)));
      await settle(tester);
      expect(find.text('Привет'), findsNothing);

      await openComments(tester, 1);
      expect(find.text('Привет'), findsOneWidget);
      expect(api.commentCalls, hasLength(2));
    },
  );

  testWidgets('should_show_the_error_with_retry_when_the_comments_fail', (
    tester,
  ) async {
    final api = FakeFeedApi(
      posts: [postOf(1, comments: 1)],
      comments: {
        1: [commentOf(1, body: 'Привет')],
      },
    )..failWith('comments', const ApiException(message: 'Нет связи'));
    await pumpFeed(tester, api);

    await openComments(tester, 1);

    expect(find.text('Нет связи'), findsOneWidget);
    expect(find.byKey(CommentComposer.fieldKey(1)), findsNothing);

    api.stopFailing('comments');
    await tester.tap(find.byKey(CommentsSection.retryKey(1)));
    await settle(tester);

    expect(find.text('Привет'), findsOneWidget);
  });

  testWidgets('should_correct_the_counter_to_the_number_the_server_counts', (
    tester,
  ) async {
    // The feed was read when the post had one comment; two are there now.
    final api = FakeFeedApi(
      posts: [postOf(1, comments: 1)],
      comments: {
        1: [commentOf(1), commentOf(2)],
      },
    );
    await pumpFeed(tester, api);
    expect(
      find.descendant(of: post(1), matching: find.text('1')),
      findsOneWidget,
    );

    await openComments(tester, 1);

    expect(
      find.descendant(of: post(1), matching: find.text('2')),
      findsOneWidget,
    );
  });

  group('writing', () {
    testWidgets('should_send_the_comment_show_it_clear_the_field_and_add_one', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 1)],
        comments: {
          1: [commentOf(1)],
        },
      );
      await pumpFeed(tester, api);
      await openComments(tester, 1);

      await tester.enterText(
        find.byKey(CommentComposer.fieldKey(1)),
        '  Согласен!  ',
      );
      await tester.pump();
      await tester.tap(find.byKey(CommentComposer.sendKey(1)));
      await settle(tester);

      expect(api.addedComments, [(postId: 1, text: 'Согласен!')]);
      expect(find.text('Согласен!'), findsOneWidget);
      expect(
        tester
            .widget<TextField>(find.byKey(CommentComposer.fieldKey(1)))
            .controller!
            .text,
        isEmpty,
      );
      expect(
        find.descendant(of: post(1), matching: find.text('2')),
        findsOneWidget,
      );
    });

    testWidgets('should_not_send_an_empty_comment', (tester) async {
      final api = FakeFeedApi(posts: [postOf(1)]);
      await pumpFeed(tester, api);
      await openComments(tester, 1);

      final sendButton = tester.widget<IconButton>(
        find.byKey(CommentComposer.sendKey(1)),
      );
      expect(sendButton.onPressed, isNull);

      await tester.enterText(find.byKey(CommentComposer.fieldKey(1)), '   ');
      await tester.pump();
      expect(
        tester
            .widget<IconButton>(find.byKey(CommentComposer.sendKey(1)))
            .onPressed,
        isNull,
      );
    });

    testWidgets(
      'should_keep_the_text_and_say_why_when_the_comment_is_refused',
      (tester) async {
        final api = FakeFeedApi(posts: [postOf(1)])
          ..failWith(
            'addComment',
            const ApiException(message: 'Пост 1 не найден', statusCode: 404),
          );
        await pumpFeed(tester, api);
        await openComments(tester, 1);

        await tester.enterText(
          find.byKey(CommentComposer.fieldKey(1)),
          'Привет',
        );
        await tester.pump();
        await tester.tap(find.byKey(CommentComposer.sendKey(1)));
        await settle(tester);

        expect(find.text('Пост 1 не найден'), findsOneWidget);
        expect(
          tester
              .widget<TextField>(find.byKey(CommentComposer.fieldKey(1)))
              .controller!
              .text,
          'Привет',
        );

        // The reason goes away as soon as the student types again.
        await tester.enterText(
          find.byKey(CommentComposer.fieldKey(1)),
          'Привет!',
        );
        await tester.pump();
        expect(find.text('Пост 1 не найден'), findsNothing);
      },
    );

    testWidgets('should_show_a_spinner_while_the_comment_is_on_its_way', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [postOf(1)]);
      final gate = api.hold('addComment');
      await pumpFeed(tester, api);
      await openComments(tester, 1);

      await tester.enterText(find.byKey(CommentComposer.fieldKey(1)), 'Привет');
      await tester.pump();
      await tester.tap(find.byKey(CommentComposer.sendKey(1)));
      await tester.pump();

      expect(
        find.descendant(
          of: find.byKey(CommentComposer.sendKey(1)),
          matching: find.byType(CircularProgressIndicator),
        ),
        findsOneWidget,
      );
      gate.complete();
      await settle(tester);
      expect(find.byType(CircularProgressIndicator), findsNothing);
    });
  });

  group('deleting', () {
    testWidgets(
      'should_offer_the_trash_on_own_comments_and_on_any_under_own_post',
      (tester) async {
        final api = FakeFeedApi(
          posts: [postOf(2, comments: 2), myPostOf(1, comments: 1)],
          comments: {
            2: [
              commentOf(21, postId: 2),
              commentOf(
                22,
                postId: 2,
                authorId: FakeFeedApi.myId,
                authorName: FakeFeedApi.myName,
              ),
            ],
            1: [commentOf(11)],
          },
        );
        await pumpFeed(tester, api);

        await openComments(tester, 2);
        expect(find.byKey(CommentTile.deleteKeyOf(21)), findsNothing);
        expect(find.byKey(CommentTile.deleteKeyOf(22)), findsOneWidget);

        await openComments(tester, 1);
        expect(
          find.byKey(CommentTile.deleteKeyOf(11)),
          findsOneWidget,
          reason: 'the post is the student\'s own',
        );
      },
    );

    testWidgets('should_ask_first_then_delete_and_count_one_less', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 2)],
        comments: {
          1: [
            commentOf(1, body: 'Чужой'),
            commentOf(
              2,
              body: 'Мой',
              authorId: FakeFeedApi.myId,
              authorName: FakeFeedApi.myName,
            ),
          ],
        },
      );
      await pumpFeed(tester, api);
      await openComments(tester, 1);

      await tester.tap(find.byKey(CommentTile.deleteKeyOf(2)));
      await transition(tester);
      expect(find.text('Удалить комментарий?'), findsOneWidget);
      expect(api.deletedComments, isEmpty);

      await tester.tap(find.byKey(confirmDeleteButton));
      await transition(tester);

      expect(api.deletedComments, [2]);
      expect(find.text('Мой'), findsNothing);
      expect(find.text('Чужой'), findsOneWidget);
      expect(find.text('Комментарий удалён'), findsOneWidget);
      expect(
        find.descendant(of: post(1), matching: find.text('1')),
        findsOneWidget,
      );
    });

    testWidgets('should_keep_the_comment_when_the_student_cancels', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 1)],
        comments: {
          1: [
            commentOf(
              1,
              body: 'Мой',
              authorId: FakeFeedApi.myId,
              authorName: FakeFeedApi.myName,
            ),
          ],
        },
      );
      await pumpFeed(tester, api);
      await openComments(tester, 1);

      await tester.tap(find.byKey(CommentTile.deleteKeyOf(1)));
      await transition(tester);
      await tester.tap(find.text('Отмена'));
      await transition(tester);

      expect(api.deletedComments, isEmpty);
      expect(find.text('Мой'), findsOneWidget);
    });

    testWidgets('should_keep_the_comment_and_say_why_when_the_server_refuses', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 1)],
        comments: {
          1: [
            commentOf(
              1,
              body: 'Мой',
              authorId: FakeFeedApi.myId,
              authorName: FakeFeedApi.myName,
            ),
          ],
        },
      )..failWith('deleteComment', const ApiException(message: 'Нет связи'));
      await pumpFeed(tester, api);
      await openComments(tester, 1);

      await tester.tap(find.byKey(CommentTile.deleteKeyOf(1)));
      await transition(tester);
      await tester.tap(find.byKey(confirmDeleteButton));
      await transition(tester);

      expect(find.text('Мой'), findsOneWidget);
      expect(find.text('Нет связи'), findsOneWidget);
    });
  });

  group('many comments', () {
    testWidgets('should_load_the_next_page_under_Pokazat_eshche', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [postOf(1, comments: 55)],
        comments: {
          1: [for (var id = 1; id <= 55; id++) commentOf(id, body: 'К$id')],
        },
      );
      await pumpFeed(tester, api);
      await openComments(tester, 1);
      expect(find.byKey(CommentsSection.loadMoreKey(1)), findsOneWidget);

      await tester.ensureVisible(find.byKey(CommentsSection.loadMoreKey(1)));
      await tester.pump();
      await tester.tap(find.byKey(CommentsSection.loadMoreKey(1)));
      await settle(tester);

      expect(api.commentCalls.last.page, 1);
      expect(find.byKey(CommentsSection.loadMoreKey(1)), findsNothing);
      await tester.ensureVisible(find.text('К55'));
      expect(find.text('К55'), findsOneWidget);
    });
  });

  testWidgets('should_not_overflow_a_360_px_phone_with_a_long_comment', (
    tester,
  ) async {
    final api = FakeFeedApi(
      posts: [myPostOf(1, comments: 1)],
      comments: {
        1: [
          commentOf(
            1,
            authorName: 'Мамытова-Абдрахманова Айгерим Нурлановна',
            body: '${'Сверхдлинноеслово' * 8} ${'длинный комментарий ' * 15}',
            createdAt: DateTime(2025, 5, 20, 8, 0),
          ),
        ],
      },
    );
    await pumpFeed(tester, api);

    await openComments(tester, 1);

    expect(tester.takeException(), isNull);
    expect(find.byType(CommentTile), findsOneWidget);
  });
}
