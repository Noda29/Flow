import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/features/feed/presentation/feed_screen.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/feed_scope_bar.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/post_card.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/post_composer_sheet.dart';
import 'package:flow_mobile/features/feed/presentation/widgets/recommended_authors.dart';
import 'package:flow_mobile/features/feed/data/models/feed_scope.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_feed_api.dart';
import '../feed_test_harness.dart';

void main() {
  useRussianLocale();

  group('recommended authors', () {
    testWidgets('should_show_the_classmates_with_Podpisatsya', (tester) async {
      final api = FakeFeedApi(
        posts: [postOf(1)],
        authors: [authorOf(9, 'Нурлан Токтогулов'), authorOf(10, 'Айгерим Ли')],
      );

      await pumpFeed(tester, api);

      expect(find.text('Рекомендуемые авторы'), findsOneWidget);
      expect(find.text('Нурлан Токтогулов'), findsOneWidget);
      expect(find.text('Айгерим Ли'), findsOneWidget);
      expect(find.text('Подписаться'), findsNWidgets(2));
      expect(api.recommendationCalls, 1);
    });

    testWidgets('should_not_show_the_block_when_nobody_is_suggested', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [postOf(1)]);

      await pumpFeed(tester, api);

      expect(find.byKey(RecommendedAuthors.blockKey), findsNothing);
      expect(find.text('Рекомендуемые авторы'), findsNothing);
    });

    testWidgets('should_show_a_skeleton_while_the_authors_load', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [postOf(1)], authors: [authorOf(9)]);
      final gate = api.hold('recommendations');

      await pumpFeed(tester, api);

      expect(find.byKey(RecommendedAuthors.blockKey), findsOneWidget);
      expect(find.byKey(RecommendedAuthors.cardKeyOf(9)), findsNothing);
      gate.complete();
      await settle(tester);
      expect(find.byKey(RecommendedAuthors.cardKeyOf(9)), findsOneWidget);
    });

    testWidgets('should_keep_the_feed_when_only_the_authors_fail', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [postOf(1, body: 'Пост')],
        authors: [authorOf(9)],
      )..failWith('recommendations', const ApiException(message: 'Нет связи'));

      await pumpFeed(tester, api);

      expect(find.text('Не удалось загрузить рекомендации'), findsOneWidget);
      expect(find.text('Пост'), findsOneWidget);

      api.stopFailing('recommendations');
      await tester.tap(find.byKey(RecommendedAuthors.retryKey));
      await settle(tester);

      expect(find.byKey(RecommendedAuthors.cardKeyOf(9)), findsOneWidget);
    });

    testWidgets('should_follow_say_so_and_take_the_author_off_the_block', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [postOf(1)],
        authors: [authorOf(9, 'Нурлан Токтогулов'), authorOf(10, 'Айгерим Ли')],
      );
      await pumpFeed(tester, api);

      await tester.tap(find.byKey(RecommendedAuthors.followKeyOf(9)));
      await settle(tester);
      await tester.pump();

      expect(api.followedAuthors, [9]);
      expect(find.byKey(RecommendedAuthors.cardKeyOf(9)), findsNothing);
      expect(find.byKey(RecommendedAuthors.cardKeyOf(10)), findsOneWidget);
      expect(find.text('Вы подписались на Нурлан Токтогулов'), findsOneWidget);
    });

    testWidgets('should_show_the_posts_of_the_new_author_in_Podpiski', (
      tester,
    ) async {
      final api = FakeFeedApi(
        posts: [
          postOf(
            1,
            authorId: 9,
            authorName: 'Нурлан Токтогулов',
            body: 'Пост Нурлана',
          ),
        ],
        authors: [authorOf(9, 'Нурлан Токтогулов')],
      );
      await pumpFeed(tester, api);
      await tester.tap(find.byKey(FeedScopeBar.keyOf(FeedScope.following)));
      await settle(tester);
      expect(find.text('Пост Нурлана'), findsNothing);

      await tester.tap(find.byKey(RecommendedAuthors.followKeyOf(9)));
      await settle(tester);
      await tester.pump();

      expect(find.text('Пост Нурлана'), findsOneWidget);
    });

    testWidgets('should_say_why_and_keep_the_button_when_following_fails', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [postOf(1)], authors: [authorOf(9)])
        ..failWith('follow', const ApiException(message: 'Нет связи'));
      await pumpFeed(tester, api);

      await tester.tap(find.byKey(RecommendedAuthors.followKeyOf(9)));
      await settle(tester);

      expect(find.text('Нет связи'), findsOneWidget);
      expect(find.byKey(RecommendedAuthors.cardKeyOf(9)), findsOneWidget);
      expect(find.text('Подписаться'), findsOneWidget);
    });
  });

  group('new post', () {
    Future<void> openSheet(WidgetTester tester) async {
      await tester.tap(find.byKey(FeedScreen.composeButton));
      await transition(tester);
    }

    testWidgets('should_open_the_form_from_the_Napisat_button', (tester) async {
      await pumpFeed(tester, FakeFeedApi());

      await openSheet(tester);

      expect(find.text('Новый пост'), findsOneWidget);
      expect(find.byKey(PostComposerSheet.bodyField), findsOneWidget);
      expect(find.text('Опубликовать'), findsOneWidget);
    });

    testWidgets('should_publish_close_the_form_and_show_the_new_post_on_top', (
      tester,
    ) async {
      final api = FakeFeedApi(posts: [postOf(1, body: 'Старый пост')]);
      await pumpFeed(tester, api);
      await openSheet(tester);

      await tester.enterText(
        find.byKey(PostComposerSheet.bodyField),
        '  Привет, кампус!  ',
      );
      await tester.tap(find.byKey(PostComposerSheet.submitButton));
      await transition(tester);
      await settle(tester);

      expect(api.published, ['Привет, кампус!']);
      expect(find.byKey(PostComposerSheet.bodyField), findsNothing);
      expect(find.text('Пост опубликован'), findsOneWidget);
      expect(find.text('Привет, кампус!'), findsOneWidget);
      expect(find.text('Старый пост'), findsOneWidget);
      // The newest post is the first one.
      expect(
        tester.getTopLeft(find.text('Привет, кампус!')).dy,
        lessThan(tester.getTopLeft(find.text('Старый пост')).dy),
      );
    });

    testWidgets('should_ask_for_a_text_and_not_publish_a_blank_post', (
      tester,
    ) async {
      final api = FakeFeedApi();
      await pumpFeed(tester, api);
      await openSheet(tester);

      await tester.enterText(find.byKey(PostComposerSheet.bodyField), '   ');
      await tester.tap(find.byKey(PostComposerSheet.submitButton));
      await tester.pump();

      expect(find.text('Напишите текст поста'), findsOneWidget);
      expect(api.published, isEmpty);
    });

    testWidgets('should_keep_the_form_and_the_text_when_the_server_refuses', (
      tester,
    ) async {
      final api = FakeFeedApi()
        ..failWith(
          'publish',
          const ApiException(message: 'Нет связи с сервером'),
        );
      await pumpFeed(tester, api);
      await openSheet(tester);

      await tester.enterText(find.byKey(PostComposerSheet.bodyField), 'Текст');
      await tester.tap(find.byKey(PostComposerSheet.submitButton));
      await settle(tester);

      expect(find.byKey(PostComposerSheet.bodyField), findsOneWidget);
      expect(find.text('Нет связи с сервером'), findsOneWidget);
      expect(find.text('Текст'), findsOneWidget);
    });

    testWidgets('should_show_the_error_of_the_text_field_under_the_field', (
      tester,
    ) async {
      final api = FakeFeedApi()
        ..failWith(
          'publish',
          const ApiException(
            message: 'Проверьте заполнение полей',
            fieldErrors: {
              'body': 'размер должен находиться в диапазоне от 0 до 5000',
            },
          ),
        );
      await pumpFeed(tester, api);
      await openSheet(tester);

      await tester.enterText(find.byKey(PostComposerSheet.bodyField), 'Текст');
      await tester.tap(find.byKey(PostComposerSheet.submitButton));
      await settle(tester);

      expect(
        find.text('размер должен находиться в диапазоне от 0 до 5000'),
        findsOneWidget,
      );
      expect(find.text('Проверьте заполнение полей'), findsNothing);
    });

    testWidgets('should_close_the_form_on_Otmena_without_publishing', (
      tester,
    ) async {
      final api = FakeFeedApi();
      await pumpFeed(tester, api);
      await openSheet(tester);

      await tester.tap(find.text('Отмена'));
      await transition(tester);

      expect(find.byKey(PostComposerSheet.bodyField), findsNothing);
      expect(api.published, isEmpty);
      expect(find.text('Пост опубликован'), findsNothing);
    });

    testWidgets('should_stay_above_the_keyboard_on_a_360_px_phone', (
      tester,
    ) async {
      await pumpFeed(tester, FakeFeedApi());
      await openSheet(tester);

      // A keyboard of about 300 logical px (the test view is in physical px).
      tester.view.viewInsets = const FakeViewPadding(bottom: 600);
      addTearDown(tester.view.resetViewInsets);
      await tester.pump();

      expect(tester.takeException(), isNull);
      expect(find.byKey(PostComposerSheet.submitButton), findsOneWidget);
      final button = tester.getRect(find.byKey(PostComposerSheet.submitButton));
      expect(button.bottom, lessThanOrEqualTo(740 - 300));
    });
  });

  testWidgets('should_scroll_a_long_feed_to_the_new_post_after_publishing', (
    tester,
  ) async {
    final api = FakeFeedApi(
      posts: [
        for (var id = 15; id >= 1; id--) postOf(id, body: 'Пост номер $id'),
      ],
    );
    await pumpFeed(tester, api);
    await tester.drag(find.byType(Scrollable).first, const Offset(0, -1200));
    await tester.pump();
    expect(
      find.byKey(PostCard.keyOf(15)),
      findsNothing,
      reason: 'scrolled away',
    );

    await tester.tap(find.byKey(FeedScreen.composeButton));
    await transition(tester);
    await tester.enterText(
      find.byKey(PostComposerSheet.bodyField),
      'Самый свежий',
    );
    await tester.tap(find.byKey(PostComposerSheet.submitButton));
    await transition(tester);
    await settle(tester);
    await tester.pump(const Duration(seconds: 1));

    expect(find.text('Самый свежий'), findsOneWidget);
  });
}
