import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/community/data/models/chat_kind.dart';
import 'package:flow_mobile/features/community/presentation/conversation_screen.dart';
import 'package:flow_mobile/features/community/presentation/widgets/chat_tile.dart';
import 'package:flow_mobile/features/community/presentation/widgets/message_bubble.dart';
import 'package:flow_mobile/features/community/presentation/widgets/message_composer.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../community_test_harness.dart';
import '../fake_community_api.dart';

void main() {
  useRussianLocale();

  /// Opens the chat [id] from the list, as a student does.
  Future<void> openChat(
    WidgetTester tester,
    FakeCommunityApi api,
    int id,
  ) async {
    await pumpCommunity(tester, api);
    await tester.tap(find.byKey(ValueKey('chat.$id')));
    await transition(tester);
  }

  /// The coloured bubble of a message (the message widget itself is as wide
  /// as the list).
  Finder bubbleOf(int messageId) => find
      .descendant(
        of: find.byKey(MessageBubble.keyOf(messageId)),
        matching: find.byType(DecoratedBox),
      )
      .first;

  String composerText(WidgetTester tester) => tester
      .widget<EditableText>(
        find.descendant(
          of: find.byKey(MessageComposer.fieldKey),
          matching: find.byType(EditableText),
        ),
      )
      .controller
      .text;

  Future<void> typeMessage(WidgetTester tester, String text) async {
    await tester.enterText(find.byKey(MessageComposer.fieldKey), text);
    await tester.pump();
  }

  bool canSend(WidgetTester tester) =>
      tester
          .widget<IconButton>(find.byKey(MessageComposer.sendKey))
          .onPressed !=
      null;

  Future<void> tapSend(WidgetTester tester) async {
    await tester.tap(find.byKey(MessageComposer.sendKey));
    await settle(tester);
  }

  final sendSpinner = find.descendant(
    of: find.byKey(MessageComposer.sendKey),
    matching: find.byType(CircularProgressIndicator),
  );

  /// A chat with two messages: Aidar's (10) and the student's own (11).
  FakeCommunityApi twoMessages() => FakeCommunityApi(
    chats: [chatOf(1, title: 'Д-23-2', unread: 1)],
    messages: {
      1: [
        messageOf(10, body: 'Ты на паре?'),
        messageOf(
          11,
          authorId: FakeCommunityApi.myId,
          authorName: FakeCommunityApi.myName,
          body: 'Да, иду',
        ),
      ],
    },
  );

  group('states', () {
    testWidgets('should_show_skeleton_and_no_composer_while_messages_load', (
      tester,
    ) async {
      final api = twoMessages();
      await pumpCommunity(tester, api);
      api.messagesGate = Completer<void>();

      await tester.tap(find.byKey(const ValueKey('chat.1')));
      await transition(tester);

      expect(find.byType(ConversationScreen), findsOneWidget);
      expect(find.byType(Skeleton), findsWidgets);
      expect(find.byKey(MessageComposer.fieldKey), findsNothing);

      api.messagesGate!.complete();
      await settle(tester);

      expect(find.text('Ты на паре?'), findsOneWidget);
      expect(find.byKey(MessageComposer.fieldKey), findsOneWidget);
    });

    testWidgets('should_show_error_and_retry_when_messages_do_not_load', (
      tester,
    ) async {
      final api = twoMessages();
      await pumpCommunity(tester, api);
      api.messagesError = const ApiException(
        message: 'Чат 1 не найден',
        statusCode: 404,
      );

      await tester.tap(find.byKey(const ValueKey('chat.1')));
      await transition(tester);
      await settle(tester);

      expect(find.text('Чат 1 не найден'), findsOneWidget);
      expect(find.byKey(MessageComposer.fieldKey), findsNothing);

      api.messagesError = null;
      await tester.tap(find.text('Повторить'));
      await settle(tester);

      expect(find.text('Ты на паре?'), findsOneWidget);
      expect(find.byKey(MessageComposer.fieldKey), findsOneWidget);
    });

    testWidgets('should_invite_to_write_first_and_keep_the_composer', (
      tester,
    ) async {
      final api = FakeCommunityApi(chats: [chatOf(1)]);

      await openChat(tester, api, 1);

      expect(find.text('Сообщений пока нет'), findsWidgets);
      expect(find.text('Напишите первым.'), findsOneWidget);
      expect(find.byKey(MessageComposer.fieldKey), findsOneWidget);
    });
  });

  group('messages', () {
    testWidgets('should_show_the_chat_title_in_the_app_bar', (tester) async {
      await openChat(tester, twoMessages(), 1);

      final appBar = find.byType(AppBar);
      expect(
        find.descendant(of: appBar, matching: find.text('Д-23-2')),
        findsOneWidget,
      );
    });

    testWidgets('should_put_the_newest_message_at_the_bottom', (tester) async {
      final api = FakeCommunityApi(
        chats: [chatOf(1)],
        messages: {
          1: [
            messageOf(10, body: 'Самое старое'),
            messageOf(11, body: 'Среднее'),
            messageOf(12, body: 'Самое новое'),
          ],
        },
      );

      await openChat(tester, api, 1);

      final oldest = tester.getTopLeft(find.text('Самое старое')).dy;
      final middle = tester.getTopLeft(find.text('Среднее')).dy;
      final newest = tester.getTopLeft(find.text('Самое новое')).dy;
      expect(oldest, lessThan(middle));
      expect(middle, lessThan(newest));
    });

    testWidgets('should_put_own_messages_on_the_right_and_name_the_others', (
      tester,
    ) async {
      await openChat(tester, twoMessages(), 1);

      final others = bubbleOf(10);
      final mine = bubbleOf(11);
      // 360 px wide screen, 12 px of padding on both sides.
      expect(tester.getTopLeft(others).dx, 12);
      expect(tester.getTopRight(mine).dx, 348);
      // Only other people's messages are signed.
      expect(
        find.descendant(of: others, matching: find.text('Айдар Мамытов')),
        findsOneWidget,
      );
      expect(find.text('Тимур Асанов'), findsNothing);
    });

    testWidgets('should_show_the_time_of_each_message', (tester) async {
      final api = FakeCommunityApi(
        chats: [chatOf(1)],
        messages: {
          1: [
            messageOf(10, createdAt: DateTime(2020, 12, 3, 9, 5)),
            messageOf(11, createdAt: todayAt(14, 7)),
          ],
        },
      );

      await openChat(tester, api, 1);

      expect(find.text('3 дек., 09:05'), findsOneWidget);
      expect(find.text('14:07'), findsOneWidget);
    });

    testWidgets('should_keep_line_breaks_and_wrap_a_long_message', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [chatOf(1)],
        messages: {
          1: [
            // The long one is the older: the short one stays on screen below.
            messageOf(10, body: 'очень длинное сообщение ' * 80),
            messageOf(11, body: 'Первая строка\nВторая строка'),
          ],
        },
      );

      await openChat(tester, api, 1);

      expect(find.text('Первая строка\nВторая строка'), findsOneWidget);
      // A bubble never gets wider than 85% of the list (336 px).
      expect(tester.getSize(bubbleOf(10)).width, lessThanOrEqualTo(336 * 0.85));
      expect(tester.takeException(), isNull);
    });

    testWidgets('should_fit_a_narrow_phone_with_a_word_that_has_no_spaces', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [chatOf(1, title: 'Очень-длинное-название-чата ' * 5)],
        messages: {
          1: [
            messageOf(
              10,
              authorName: 'Очень Длинное Имя Автора Сообщения ' * 4,
              body: 'ш' * 400,
            ),
            messageOf(
              11,
              authorId: FakeCommunityApi.myId,
              authorName: FakeCommunityApi.myName,
              body: 'я' * 400,
            ),
          ],
        },
      );

      await openChat(tester, api, 1);

      expect(find.byKey(MessageBubble.keyOf(10)), findsOneWidget);
      expect(tester.takeException(), isNull);
    });
  });

  group('unread', () {
    testWidgets('should_mark_the_chat_read_on_the_server_when_it_is_opened', (
      tester,
    ) async {
      final api = twoMessages();
      expect(api.chatList.single.unread, 1);

      await openChat(tester, api, 1);

      // Reading the messages is what resets the counter on the server.
      expect(api.messagesCalls.single, (chatId: 1, after: null, limit: 100));
      expect(api.chatList.single.unread, 0);
    });

    testWidgets('should_show_no_badge_in_the_list_after_going_back', (
      tester,
    ) async {
      final api = twoMessages();
      await openChat(tester, api, 1);

      await tester.pageBack();
      await transition(tester);

      expect(find.byType(ConversationScreen), findsNothing);
      expect(find.byKey(ChatTile.unreadKey(1)), findsNothing);
    });
  });

  group('sending', () {
    testWidgets('should_enable_send_only_when_there_is_something_to_send', (
      tester,
    ) async {
      await openChat(tester, twoMessages(), 1);
      expect(canSend(tester), isFalse);

      await typeMessage(tester, '   \n  ');
      expect(canSend(tester), isFalse);

      await typeMessage(tester, 'Привет');
      expect(canSend(tester), isTrue);
    });

    testWidgets('should_send_the_trimmed_text_and_show_the_message', (
      tester,
    ) async {
      final api = twoMessages();
      await openChat(tester, api, 1);

      await typeMessage(tester, '  Привет всем  ');
      await tapSend(tester);

      expect(api.sent.single, (chatId: 1, body: 'Привет всем'));
      expect(composerText(tester), isEmpty);
      expect(canSend(tester), isFalse);
      // The message is on screen, below the others, on the right.
      expect(find.text('Привет всем'), findsOneWidget);
      final newest = tester.getTopLeft(find.text('Привет всем')).dy;
      expect(newest, greaterThan(tester.getTopLeft(find.text('Да, иду')).dy));
    });

    testWidgets('should_send_a_message_in_a_chat_nobody_has_written_in', (
      tester,
    ) async {
      final api = FakeCommunityApi(chats: [chatOf(1)]);
      await openChat(tester, api, 1);

      await typeMessage(tester, 'Первое сообщение');
      await tapSend(tester);

      expect(find.text('Напишите первым.'), findsNothing);
      expect(find.text('Первое сообщение'), findsOneWidget);
    });

    testWidgets('should_scroll_down_to_a_sent_message_from_old_history', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [chatOf(1)],
        messages: {
          1: [for (var id = 10; id < 50; id++) messageOf(id)],
        },
      );
      await openChat(tester, api, 1);
      // The student has scrolled up to read old messages.
      await tester.fling(find.byType(ListView), const Offset(0, 600), 3000);
      await tester.pump(const Duration(seconds: 1));
      expect(find.byKey(MessageBubble.keyOf(49)), findsNothing);

      await typeMessage(tester, 'Ответ');
      await tapSend(tester);
      await tester.pump(const Duration(milliseconds: 500));

      expect(find.text('Ответ'), findsOneWidget);
      expect(tester.getTopLeft(find.text('Ответ')).dy, lessThan(740));
    });

    testWidgets('should_show_a_spinner_and_send_once_while_it_is_on_its_way', (
      tester,
    ) async {
      final api = twoMessages()..sendGate = Completer<void>();
      await openChat(tester, api, 1);
      await typeMessage(tester, 'Привет');

      await tester.tap(find.byKey(MessageComposer.sendKey));
      await tester.pump();
      await tester.tap(
        find.byKey(MessageComposer.sendKey),
        warnIfMissed: false,
      );
      await tester.pump();

      expect(sendSpinner, findsOneWidget);
      expect(canSend(tester), isFalse);
      expect(api.sent, hasLength(1));

      api.sendGate!.complete();
      await settle(tester);

      expect(sendSpinner, findsNothing);
      expect(composerText(tester), isEmpty);
      expect(find.text('Привет'), findsOneWidget);
    });

    testWidgets('should_keep_the_text_and_say_why_when_sending_fails', (
      tester,
    ) async {
      final api = twoMessages()
        ..sendError = const ApiException(message: 'Сервер не отвечает');
      await openChat(tester, api, 1);
      await typeMessage(tester, 'Привет');

      await tapSend(tester);

      expect(find.text('Сервер не отвечает'), findsOneWidget);
      expect(composerText(tester), 'Привет');
      expect(canSend(tester), isTrue);
      expect(find.text('Привет'), findsOneWidget); // only in the field

      // Typing on hides the reason; the second try goes through.
      await typeMessage(tester, 'Привет!');
      expect(find.text('Сервер не отвечает'), findsNothing);
      api.sendError = null;
      await tapSend(tester);

      expect(api.sent.map((s) => s.body), ['Привет', 'Привет!']);
      expect(composerText(tester), isEmpty);
      expect(find.text('Привет!'), findsOneWidget);
    });

    testWidgets('should_use_a_general_text_when_the_failure_is_unknown', (
      tester,
    ) async {
      final api = twoMessages()..sendError = StateError('boom');
      await openChat(tester, api, 1);
      await typeMessage(tester, 'Привет');

      await tapSend(tester);

      expect(find.text('Не удалось отправить сообщение'), findsOneWidget);
    });

    testWidgets('should_keep_what_was_typed_while_the_message_was_on_its_way', (
      tester,
    ) async {
      final api = twoMessages()..sendGate = Completer<void>();
      await openChat(tester, api, 1);
      await typeMessage(tester, 'Привет');
      await tester.tap(find.byKey(MessageComposer.sendKey));
      await tester.pump();

      await typeMessage(tester, 'Привет, а ещё');
      api.sendGate!.complete();
      await settle(tester);

      expect(api.sent.single.body, 'Привет');
      expect(composerText(tester), 'Привет, а ещё');
    });

    testWidgets('should_not_take_more_than_2000_characters', (tester) async {
      await openChat(tester, twoMessages(), 1);

      await typeMessage(tester, 'а' * 2100);

      expect(composerText(tester), hasLength(MessageComposer.maxLength));
    });
  });

  group('polling', () {
    testWidgets('should_show_a_new_message_of_somebody_else_after_a_poll', (
      tester,
    ) async {
      final api = twoMessages();
      await openChat(tester, api, 1);
      api.incoming(1, 'Преподаватель отменил пару');

      // Opening the chat took a second of the four.
      await tester.pump(const Duration(seconds: 2));
      expect(find.text('Преподаватель отменил пару'), findsNothing);
      await tester.pump(const Duration(seconds: 1));
      await settle(tester);

      expect(find.text('Преподаватель отменил пару'), findsOneWidget);
      // Only the news were asked for, after the last message on screen.
      expect(api.messagesCalls.last, (chatId: 1, after: 11, limit: 100));
      // And the chat stays read: no badge appears behind the conversation.
      expect(api.chatList.single.unread, 0);
    });

    testWidgets(
      'should_not_poll_while_its_tab_is_hidden_and_catch_up_when_shown',
      (tester) async {
        final shown = ValueNotifier(true);
        addTearDown(shown.dispose);
        final api = twoMessages();
        await pumpCommunity(
          tester,
          api,
          home: HiddenWhen(
            shown,
            child: ConversationScreen(chat: chatOf(1, title: 'Д-23-2')),
          ),
        );
        await settle(tester);
        final calls = api.messagesCalls.length;

        // Another tab is opened: the chat stays, but it stops asking.
        shown.value = false;
        await tester.pump(); // the next frame hides the tab
        for (var i = 0; i < 3; i++) {
          await tester.pump(const Duration(seconds: 4));
          await settle(tester);
        }
        expect(api.messagesCalls.length, calls);

        // Back on the tab: the news at once, after the last message on screen.
        api.incoming(1, 'Пока вкладка была скрыта');
        shown.value = true;
        await settle(tester);
        expect(api.messagesCalls.length, calls + 1);
        expect(api.messagesCalls.last, (chatId: 1, after: 11, limit: 100));
        expect(find.text('Пока вкладка была скрыта'), findsOneWidget);
      },
    );

    testWidgets('should_not_repeat_messages_when_polls_find_nothing', (
      tester,
    ) async {
      await openChat(tester, twoMessages(), 1);

      for (var i = 0; i < 3; i++) {
        await tester.pump(const Duration(seconds: 4));
        await settle(tester);
      }

      expect(find.byType(MessageBubble), findsNWidgets(2));
    });

    testWidgets('should_not_show_an_error_when_a_poll_fails', (tester) async {
      final api = twoMessages();
      await openChat(tester, api, 1);
      api.incoming(1, 'Пропущенное');
      api.messagesError = const ApiException(message: 'Нет соединения');

      await tester.pump(const Duration(seconds: 4));
      await settle(tester);

      expect(find.text('Нет соединения'), findsNothing);
      expect(find.text('Повторить'), findsNothing);
      expect(find.byType(MessageBubble), findsNWidgets(2));

      // The connection is back: the missed message arrives with the next poll.
      api.messagesError = null;
      await tester.pump(const Duration(seconds: 4));
      await settle(tester);

      expect(find.text('Пропущенное'), findsOneWidget);
    });

    testWidgets('should_show_both_messages_when_somebody_writes_before_mine', (
      tester,
    ) async {
      // Aidar writes, the student answers before the next poll: the answer
      // must not make the poll skip Aidar's message.
      final api = twoMessages();
      await openChat(tester, api, 1);
      api.incoming(1, 'А ты где?');
      await typeMessage(tester, 'Уже в аудитории');
      await tapSend(tester);

      await tester.pump(const Duration(seconds: 4));
      await settle(tester);

      expect(api.messagesCalls.last.after, 11);
      expect(find.text('А ты где?'), findsOneWidget);
      expect(find.text('Уже в аудитории'), findsOneWidget);
      expect(find.byType(MessageBubble), findsNWidgets(4));
      final theirs = tester.getTopLeft(find.text('А ты где?')).dy;
      final mine = tester.getTopLeft(find.text('Уже в аудитории')).dy;
      expect(theirs, lessThan(mine));
    });

    testWidgets('should_stop_asking_when_the_student_leaves_the_chat', (
      tester,
    ) async {
      final api = twoMessages();
      await openChat(tester, api, 1);
      await tester.pageBack();
      await transition(tester);
      final before = api.messagesCalls.length;

      for (var i = 0; i < 3; i++) {
        await tester.pump(const Duration(seconds: 4));
        await settle(tester);
      }

      expect(api.messagesCalls, hasLength(before));
    });
  });

  group('layout', () {
    testWidgets('should_keep_the_composer_above_the_keyboard', (tester) async {
      await openChat(tester, twoMessages(), 1);
      // 300 logical px of keyboard on a 740 px phone.
      tester.view.viewInsets = const FakeViewPadding(bottom: 600);
      addTearDown(tester.view.resetViewInsets);

      await tester.tap(find.byKey(MessageComposer.fieldKey));
      await tester.pump(const Duration(milliseconds: 400));

      final field = tester.getBottomLeft(find.byKey(MessageComposer.fieldKey));
      expect(field.dy, lessThanOrEqualTo(740 - 300));
      expect(find.text('Ты на паре?'), findsOneWidget);
      expect(tester.takeException(), isNull);
    });

    testWidgets('should_grow_the_field_for_a_long_text_and_not_overflow', (
      tester,
    ) async {
      await openChat(tester, twoMessages(), 1);

      await typeMessage(tester, 'Длинный текст сообщения. ' * 60);

      expect(tester.takeException(), isNull);
      expect(find.byKey(MessageComposer.sendKey), findsOneWidget);
    });

    testWidgets('should_work_in_a_personal_chat_too', (tester) async {
      final api = FakeCommunityApi(
        chats: [chatOf(2, title: 'Айдар Мамытов', kind: ChatKind.direct)],
        messages: {
          2: [messageOf(10, chatId: 2, body: 'Привет!')],
        },
      );

      await openChat(tester, api, 2);

      expect(find.text('Привет!'), findsOneWidget);
      expect(
        find.descendant(
          of: find.byType(AppBar),
          matching: find.text('Айдар Мамытов'),
        ),
        findsOneWidget,
      );
    });
  });
}
