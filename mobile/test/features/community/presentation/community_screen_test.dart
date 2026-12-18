import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/community/application/community_providers.dart';
import 'package:flow_mobile/features/community/data/models/chat_kind.dart';
import 'package:flow_mobile/features/community/presentation/community_screen.dart';
import 'package:flow_mobile/features/community/presentation/conversation_screen.dart';
import 'package:flow_mobile/features/community/presentation/widgets/chat_tile.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../community_test_harness.dart';
import '../fake_community_api.dart';

void main() {
  useRussianLocale();

  /// The text of the unread counter of a chat, or null when there is none.
  String? unreadOf(WidgetTester tester, int chatId) {
    final badge = find.byKey(ChatTile.unreadKey(chatId));
    if (badge.evaluate().isEmpty) return null;
    return tester
        .widget<Text>(find.descendant(of: badge, matching: find.byType(Text)))
        .data;
  }

  group('states', () {
    testWidgets('should_show_skeleton_while_the_chats_are_loading', (
      tester,
    ) async {
      final api = FakeCommunityApi(chats: [chatOf(1)])
        ..chatsGate = Completer<void>();

      await pumpCommunity(tester, api);

      expect(find.byType(Skeleton), findsWidgets);
      expect(find.byType(ChatTile), findsNothing);
    });

    testWidgets('should_show_the_empty_state_when_there_are_no_chats', (
      tester,
    ) async {
      await pumpCommunity(tester, FakeCommunityApi());

      expect(find.text('Чатов пока нет'), findsOneWidget);
      expect(find.text('Чат вашей группы появится здесь.'), findsOneWidget);
    });

    testWidgets('should_show_error_and_retry_when_the_chats_do_not_load', (
      tester,
    ) async {
      final api = FakeCommunityApi(chats: [chatOf(1)])
        ..chatsError = const ApiException(message: 'Сервер не отвечает');
      await pumpCommunity(tester, api);

      expect(find.text('Сервер не отвечает'), findsOneWidget);

      api.chatsError = null;
      await tester.tap(find.text('Повторить'));
      await settle(tester);

      expect(find.byType(ChatTile), findsOneWidget);
    });
  });

  group('list', () {
    testWidgets('should_show_title_last_message_time_and_unread_counter', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [
          chatOf(
            1,
            title: 'Д-23-2',
            lastMessage: 'Завтра пары не будет',
            lastMessageAt: todayAt(12, 30),
            unread: 3,
          ),
        ],
      );

      await pumpCommunity(tester, api);

      expect(find.text('Д-23-2'), findsOneWidget);
      expect(find.text('Завтра пары не будет'), findsOneWidget);
      expect(find.text('12:30'), findsOneWidget);
      expect(unreadOf(tester, 1), '3');
      expect(find.text('Личный'), findsNothing);
    });

    testWidgets('should_mark_a_personal_chat_and_show_the_date_of_an_old_one', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [
          chatOf(
            2,
            title: 'Айдар Мамытов',
            kind: ChatKind.direct,
            lastMessage: 'Привет',
            lastMessageAt: DateTime(2020, 12, 15, 10),
          ),
        ],
      );

      await pumpCommunity(tester, api);

      expect(find.text('Айдар Мамытов'), findsOneWidget);
      expect(find.text('Личный'), findsOneWidget);
      expect(find.text('15 дек.'), findsOneWidget);
      expect(unreadOf(tester, 2), isNull);
    });

    testWidgets('should_say_so_when_nobody_has_written_in_a_chat_yet', (
      tester,
    ) async {
      await pumpCommunity(tester, FakeCommunityApi(chats: [chatOf(1)]));

      expect(find.text('Сообщений пока нет'), findsOneWidget);
    });

    testWidgets('should_show_99_plus_when_there_are_a_hundred_unread', (
      tester,
    ) async {
      final api = FakeCommunityApi(chats: [chatOf(1, unread: 120)]);

      await pumpCommunity(tester, api);

      expect(unreadOf(tester, 1), '99+');
    });

    testWidgets('should_keep_the_order_of_the_server', (tester) async {
      final api = FakeCommunityApi(
        chats: [
          chatOf(1, title: 'Вторая'),
          chatOf(2, title: 'Первая'),
        ],
      );

      await pumpCommunity(tester, api);

      final first = tester.getTopLeft(find.text('Вторая')).dy;
      final second = tester.getTopLeft(find.text('Первая')).dy;
      expect(first, lessThan(second));
    });

    testWidgets('should_show_the_initials_of_the_title_in_the_avatar', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [chatOf(1, title: 'Тимур Асанов', kind: ChatKind.direct)],
      );

      await pumpCommunity(tester, api);

      expect(find.text('ТА'), findsOneWidget);
    });

    testWidgets('should_fit_a_narrow_phone_with_long_text_and_many_badges', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [
          chatOf(
            1,
            title: 'Очень-длинное-название-чата ' * 5,
            kind: ChatKind.direct,
            lastMessage: 'Очень длинное последнее сообщение ' * 10,
            lastMessageAt: DateTime(2020, 12, 15, 10),
            unread: 1234,
          ),
        ],
      );

      await pumpCommunity(tester, api);

      expect(find.byType(ChatTile), findsOneWidget);
      expect(tester.takeException(), isNull);
    });
  });

  group('opening a chat', () {
    testWidgets('should_open_the_conversation_with_its_messages', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [chatOf(1, title: 'Д-23-2', unread: 2)],
        messages: {
          1: [messageOf(10, body: 'Привет всем'), messageOf(11)],
        },
      );
      await pumpCommunity(tester, api);

      await tester.tap(find.byKey(const ValueKey('chat.1')));
      await transition(tester);

      expect(find.byType(ConversationScreen), findsOneWidget);
      expect(find.text('Привет всем'), findsOneWidget);
      expect(api.messagesCalls.single.chatId, 1);
    });

    testWidgets('should_tell_a_screen_reader_that_a_chat_is_a_button', (
      tester,
    ) async {
      final semantics = tester.ensureSemantics();
      await pumpCommunity(tester, FakeCommunityApi(chats: [chatOf(1)]));

      expect(
        tester.getSemantics(find.byKey(const ValueKey('chat.1'))),
        isSemantics(isButton: true, hasTapAction: true),
      );
      semantics.dispose();
    });

    testWidgets('should_clear_the_badge_when_the_chat_is_opened', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [chatOf(1, unread: 3), chatOf(2, unread: 5)],
        messages: {
          1: [messageOf(10), messageOf(11), messageOf(12)],
        },
      );
      final container = await pumpCommunity(tester, api);
      expect(unreadOf(tester, 1), '3');

      await tester.tap(find.byKey(const ValueKey('chat.1')));
      await transition(tester);

      // Cleared in the list under the conversation, before the list reloads.
      final chats = container.read(chatsProvider).requireValue;
      expect(chats.map((c) => c.unread), [0, 5]);

      await tester.pageBack();
      await transition(tester);

      expect(find.byType(ConversationScreen), findsNothing);
      expect(unreadOf(tester, 1), isNull);
      expect(unreadOf(tester, 2), '5');
    });

    testWidgets('should_reload_the_list_when_the_student_comes_back', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [
          chatOf(1),
          chatOf(2, title: 'Другой'),
        ],
        messages: {
          1: [messageOf(10)],
        },
      );
      await pumpCommunity(tester, api);
      await tester.tap(find.byKey(const ValueKey('chat.1')));
      await transition(tester);
      final before = api.chatsCalls;
      // Somebody writes to the other chat while this one is open.
      api.incoming(2, 'Пока ты читал');

      await tester.pageBack();
      await transition(tester);

      expect(api.chatsCalls, before + 1);
      expect(unreadOf(tester, 2), '1');
      expect(find.text('Пока ты читал'), findsOneWidget);
    });
  });

  group('polling', () {
    testWidgets('should_reload_the_list_every_four_seconds', (tester) async {
      final api = FakeCommunityApi(chats: [chatOf(1)]);
      await pumpCommunity(tester, api);
      expect(api.chatsCalls, 1);
      api.incoming(1, 'Новое сообщение');

      await tester.pump(const Duration(seconds: 3));
      expect(api.chatsCalls, 1);
      await tester.pump(const Duration(seconds: 1));
      await settle(tester);

      expect(api.chatsCalls, 2);
      expect(unreadOf(tester, 1), '1');
      expect(find.text('Новое сообщение'), findsOneWidget);
    });

    testWidgets('should_not_poll_while_a_conversation_covers_the_list', (
      tester,
    ) async {
      final api = FakeCommunityApi(
        chats: [chatOf(1)],
        messages: {
          1: [messageOf(10)],
        },
      );
      await pumpCommunity(tester, api);
      await tester.tap(find.byKey(const ValueKey('chat.1')));
      await transition(tester);
      final before = api.chatsCalls;

      for (var i = 0; i < 3; i++) {
        await tester.pump(const Duration(seconds: 4));
        await settle(tester);
      }
      expect(api.chatsCalls, before);

      // Back on the list: one reload at once, then the poll goes on.
      await tester.pageBack();
      await transition(tester);
      expect(api.chatsCalls, before + 1);
      await tester.pump(const Duration(seconds: 4));
      await settle(tester);
      expect(api.chatsCalls, before + 2);
    });

    testWidgets(
      'should_not_poll_while_its_tab_is_hidden_and_reload_when_shown',
      (tester) async {
        final shown = ValueNotifier(true);
        addTearDown(shown.dispose);
        final api = FakeCommunityApi(chats: [chatOf(1)]);
        await pumpCommunity(
          tester,
          api,
          home: HiddenWhen(shown, child: const CommunityScreen()),
        );
        expect(api.chatsCalls, 1);

        // Another tab is opened: the list stays, but it stops asking.
        shown.value = false;
        await tester.pump(); // the next frame hides the tab
        for (var i = 0; i < 3; i++) {
          await tester.pump(const Duration(seconds: 4));
          await settle(tester);
        }
        expect(api.chatsCalls, 1);

        // Back on the tab: one reload at once, then the poll goes on.
        api.incoming(1, 'Пока вкладка была скрыта');
        shown.value = true;
        await settle(tester);
        expect(api.chatsCalls, 2);
        expect(unreadOf(tester, 1), '1');
        await tester.pump(const Duration(seconds: 4));
        await settle(tester);
        expect(api.chatsCalls, 3);
      },
    );

    testWidgets('should_keep_the_list_when_a_poll_fails', (tester) async {
      final api = FakeCommunityApi(chats: [chatOf(1, title: 'Д-23-2')]);
      await pumpCommunity(tester, api);
      api.chatsError = const ApiException(message: 'Нет соединения');

      await tester.pump(const Duration(seconds: 4));
      await settle(tester);

      expect(api.chatsCalls, 2);
      expect(find.text('Д-23-2'), findsOneWidget);
      expect(find.text('Нет соединения'), findsNothing);
      expect(find.text('Повторить'), findsNothing);
    });

    testWidgets('should_not_poll_while_the_first_load_is_running', (
      tester,
    ) async {
      final api = FakeCommunityApi(chats: [chatOf(1)])
        ..chatsGate = Completer<void>();
      await pumpCommunity(tester, api);

      await tester.pump(const Duration(seconds: 4));
      await tester.pump(const Duration(seconds: 4));

      expect(api.chatsCalls, 1);
    });

    testWidgets('should_replace_the_error_when_a_poll_gets_through', (
      tester,
    ) async {
      final api = FakeCommunityApi(chats: [chatOf(1, title: 'Д-23-2')])
        ..chatsError = const ApiException(message: 'Нет соединения');
      await pumpCommunity(tester, api);
      expect(find.text('Нет соединения'), findsOneWidget);

      api.chatsError = null;
      await tester.pump(const Duration(seconds: 4));
      await settle(tester);

      expect(find.text('Нет соединения'), findsNothing);
      expect(find.text('Д-23-2'), findsOneWidget);
    });
  });

  group('pull to refresh', () {
    testWidgets('should_reload_the_list_when_it_is_pulled_down', (
      tester,
    ) async {
      final api = FakeCommunityApi(chats: [chatOf(1)]);
      await pumpCommunity(tester, api);
      api.incoming(1, 'Пока тянули');

      await tester.fling(find.byType(ListView), const Offset(0, 400), 1000);
      await tester.pump();
      await tester.pump(const Duration(seconds: 1));
      await tester.pump(const Duration(seconds: 1));

      expect(api.chatsCalls, 2);
      expect(find.text('Пока тянули'), findsOneWidget);
    });

    testWidgets('should_say_so_when_the_list_cannot_be_reloaded', (
      tester,
    ) async {
      final api = FakeCommunityApi(chats: [chatOf(1, title: 'Д-23-2')]);
      await pumpCommunity(tester, api);
      api.chatsError = const ApiException(message: 'Нет соединения');

      await tester.fling(find.byType(ListView), const Offset(0, 400), 1000);
      await tester.pump();
      await tester.pump(const Duration(seconds: 1));
      await tester.pump(const Duration(seconds: 1));

      expect(find.text('Не удалось обновить чаты'), findsOneWidget);
      expect(find.text('Д-23-2'), findsOneWidget);
    });
  });
}
