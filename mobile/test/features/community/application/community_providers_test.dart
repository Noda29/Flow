import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/auth/auth_state.dart';
import 'package:flow_mobile/features/community/application/community_providers.dart';
import 'package:flow_mobile/features/community/data/community_api.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';

import '../fake_community_api.dart';

/// Nobody is signed in.
class _SignedOut extends AuthNotifier {
  @override
  AuthState build() => const Unauthenticated();
}

void main() {
  ProviderContainer containerFor(FakeCommunityApi api) =>
      ProviderContainer.test(
        overrides: [
          communityApiProvider.overrideWithValue(api),
          authProvider.overrideWith(() => FakeAuth(studentUser())),
        ],
      );

  group('chatsProvider', () {
    test('should_load_the_chats_in_the_order_of_the_server', () async {
      final api = FakeCommunityApi(
        chats: [chatOf(2, unread: 1), chatOf(1), chatOf(3)],
      );
      final container = containerFor(api)..listen(chatsProvider, (_, _) {});

      final chats = await container.read(chatsProvider.future);

      expect(chats.map((c) => c.id), [2, 1, 3]);
      expect(api.chatsCalls, 1);
    });

    test('should_keep_the_list_on_screen_while_it_is_reloaded', () async {
      final api = FakeCommunityApi(chats: [chatOf(1)]);
      final states = <AsyncValue<Object?>>[];
      final container = containerFor(api)
        ..listen(chatsProvider, (_, next) => states.add(next));
      await container.read(chatsProvider.future);
      states.clear();
      api.chatList = [chatOf(1, unread: 4), chatOf(2)];

      final updated = await container.read(chatsProvider.notifier).refresh();

      expect(updated, isTrue);
      // Straight from the old list to the new one: no skeleton in between.
      expect(states, hasLength(1));
      expect(states.single.hasValue, isTrue);
      expect(states.single.isLoading, isFalse);
      expect(container.read(chatsProvider).requireValue, hasLength(2));
      expect(container.read(chatsProvider).requireValue.first.unread, 4);
    });

    test('should_keep_the_old_list_and_say_so_when_the_reload_fails', () async {
      final api = FakeCommunityApi(chats: [chatOf(1)]);
      final container = containerFor(api)..listen(chatsProvider, (_, _) {});
      await container.read(chatsProvider.future);
      api.chatsError = const ApiException(message: 'Нет соединения');

      final updated = await container.read(chatsProvider.notifier).refresh();

      expect(updated, isFalse);
      final state = container.read(chatsProvider);
      expect(state.hasError, isFalse);
      expect(state.requireValue.single.id, 1);
    });

    test('should_surface_the_error_when_the_first_load_fails', () async {
      final api = FakeCommunityApi()
        ..chatsError = const ApiException(message: 'Сервер не отвечает');
      final container = containerFor(api)..listen(chatsProvider, (_, _) {});

      await expectLater(
        container.read(chatsProvider.future),
        throwsA(isA<ApiException>()),
      );

      expect(container.read(chatsProvider).hasError, isTrue);
    });

    test('should_clear_the_badge_of_the_chat_that_was_opened', () async {
      final api = FakeCommunityApi(
        chats: [chatOf(1, unread: 3), chatOf(2, unread: 5)],
      );
      final container = containerFor(api)..listen(chatsProvider, (_, _) {});
      await container.read(chatsProvider.future);

      container.read(chatsProvider.notifier).markRead(1);

      final chats = container.read(chatsProvider).requireValue;
      expect(chats.map((c) => c.unread), [0, 5]);
      // Nothing else of the chat changed.
      expect(chats.first.title, 'Д-23-1');
    });

    test('should_not_notify_when_the_chat_has_nothing_unread', () async {
      final api = FakeCommunityApi(chats: [chatOf(1)]);
      var changes = 0;
      final container = containerFor(api)
        ..listen(chatsProvider, (_, _) => changes++);
      await container.read(chatsProvider.future);
      final before = changes;

      container.read(chatsProvider.notifier)
        ..markRead(1)
        ..markRead(99);

      expect(changes, before);
    });

    test('should_ignore_mark_read_before_the_list_has_loaded', () {
      final api = FakeCommunityApi(chats: [chatOf(1, unread: 2)])
        ..chatsGate = Completer<void>();
      final container = containerFor(api)..listen(chatsProvider, (_, _) {});

      container.read(chatsProvider.notifier).markRead(1);

      expect(container.read(chatsProvider).isLoading, isTrue);
    });
  });

  group('chatMessagesProvider', () {
    final chat = chatOf(1, unread: 2);

    test('should_load_the_latest_messages_oldest_first', () async {
      final api = FakeCommunityApi(
        chats: [chat],
        messages: {
          1: [messageOf(10), messageOf(11), messageOf(12)],
        },
      );
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});

      final messages = await container.read(provider.future);

      expect(messages.map((m) => m.id), [10, 11, 12]);
      expect(api.messagesCalls.single, (chatId: 1, after: null, limit: 100));
    });

    test('should_sort_by_id_when_the_server_order_is_off', () async {
      final api = FakeCommunityApi(
        chats: [chat],
        messages: {
          1: [messageOf(12), messageOf(10), messageOf(11)],
        },
      );
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});

      final messages = await container.read(provider.future);

      expect(messages.map((m) => m.id), [10, 11, 12]);
    });

    test('should_ask_only_for_newer_messages_when_it_polls', () async {
      final api = FakeCommunityApi(
        chats: [chat],
        messages: {
          1: [messageOf(10), messageOf(11)],
        },
      );
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});
      await container.read(provider.future);
      final incoming = api.incoming(1, 'Новое');

      await container.read(provider.notifier).poll();

      expect(api.messagesCalls.last, (chatId: 1, after: 11, limit: 100));
      final messages = container.read(provider).requireValue;
      expect(messages.map((m) => m.id), [10, 11, incoming.id]);
      expect(messages.last.body, 'Новое');
    });

    test('should_move_the_cursor_on_with_every_poll', () async {
      final api = FakeCommunityApi(
        chats: [chat],
        messages: {
          1: [messageOf(10)],
        },
      );
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});
      await container.read(provider.future);
      final first = api.incoming(1, 'Раз');
      await container.read(provider.notifier).poll();
      api.incoming(1, 'Два');

      await container.read(provider.notifier).poll();

      expect(api.messagesCalls.last.after, first.id);
      expect(container.read(provider).requireValue.map((m) => m.body), [
        'Сообщение 10',
        'Раз',
        'Два',
      ]);
    });

    test('should_not_notify_when_the_poll_finds_nothing_new', () async {
      final api = FakeCommunityApi(
        chats: [chat],
        messages: {
          1: [messageOf(10)],
        },
      );
      final provider = chatMessagesProvider(1);
      var changes = 0;
      final container = containerFor(api)
        ..listen(provider, (_, _) => changes++);
      await container.read(provider.future);
      final before = changes;

      await container.read(provider.notifier).poll();

      expect(changes, before);
      expect(container.read(provider).requireValue, hasLength(1));
    });

    test('should_not_show_a_failed_poll_as_an_error', () async {
      final api = FakeCommunityApi(
        chats: [chat],
        messages: {
          1: [messageOf(10)],
        },
      );
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});
      await container.read(provider.future);
      api.incoming(1, 'Пока не дойдёт');
      api.messagesError = const ApiException(message: 'Нет соединения');

      await container.read(provider.notifier).poll();

      var state = container.read(provider);
      expect(state.hasError, isFalse);
      expect(state.requireValue.map((m) => m.id), [10]);

      // The next poll gets the message that was missed.
      api.messagesError = null;
      await container.read(provider.notifier).poll();
      state = container.read(provider);
      expect(state.requireValue.map((m) => m.body), [
        'Сообщение 10',
        'Пока не дойдёт',
      ]);
    });

    test('should_skip_a_poll_while_the_previous_one_is_running', () async {
      final api = FakeCommunityApi(
        chats: [chat],
        messages: {
          1: [messageOf(10)],
        },
      );
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});
      await container.read(provider.future);
      api.incoming(1, 'Новое');
      api.messagesGate = Completer<void>();

      final first = container.read(provider.notifier).poll();
      final second = container.read(provider.notifier).poll();
      api.messagesGate!.complete();
      await Future.wait([first, second]);

      // One request for the initial load and one for both polls.
      expect(api.messagesCalls, hasLength(2));
      expect(container.read(provider).requireValue, hasLength(2));
    });

    test('should_not_poll_before_the_messages_have_loaded', () async {
      final api = FakeCommunityApi(chats: [chat])
        ..messagesGate = Completer<void>();
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});

      await container.read(provider.notifier).poll();

      expect(api.messagesCalls, hasLength(1));
      api.messagesGate!.complete();
      await container.read(provider.future);
    });

    test('should_poll_without_a_cursor_in_a_chat_that_was_empty', () async {
      final api = FakeCommunityApi(chats: [chat]);
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});
      expect(await container.read(provider.future), isEmpty);
      api.incoming(1, 'Первое сообщение');

      await container.read(provider.notifier).poll();

      expect(api.messagesCalls.last.after, isNull);
      expect(
        container.read(provider).requireValue.single.body,
        'Первое сообщение',
      );
    });

    test('should_add_a_sent_message_at_once_and_return_it', () async {
      final api = FakeCommunityApi(
        chats: [chat],
        messages: {
          1: [messageOf(10)],
        },
      );
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});
      await container.read(provider.future);

      final message = await container.read(provider.notifier).send('Привет');

      expect(api.sent.single, (chatId: 1, body: 'Привет'));
      expect(message.authorId, FakeCommunityApi.myId);
      final messages = container.read(provider).requireValue;
      expect(messages.map((m) => m.body), ['Сообщение 10', 'Привет']);
      expect(messages.last.id, message.id);
    });

    test(
      'should_not_lose_a_message_written_just_before_the_students_own',
      () async {
        // Aidar writes (11) and the student answers (12) before the next poll.
        // The poll must still ask `after=10`, not `after=12`, or 11 is lost.
        final api = FakeCommunityApi(
          chats: [chat],
          messages: {
            1: [messageOf(10)],
          },
        );
        final provider = chatMessagesProvider(1);
        final container = containerFor(api)..listen(provider, (_, _) {});
        await container.read(provider.future);
        final aidar = api.incoming(1, 'Ты на паре?');
        final mine = await container.read(provider.notifier).send('Да, иду');

        await container.read(provider.notifier).poll();

        expect(api.messagesCalls.last.after, 10);
        final ids = container.read(provider).requireValue.map((m) => m.id);
        expect(ids, [10, aidar.id, mine.id]);
        expect(ids.toSet(), hasLength(ids.length));
      },
    );

    test('should_keep_the_messages_when_sending_fails', () async {
      final api = FakeCommunityApi(
        chats: [chat],
        messages: {
          1: [messageOf(10)],
        },
      )..sendError = const ApiException(message: 'Сервер не отвечает');
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});
      await container.read(provider.future);

      await expectLater(
        container.read(provider.notifier).send('Привет'),
        throwsA(isA<ApiException>()),
      );

      expect(container.read(provider).requireValue.map((m) => m.id), [10]);
    });

    test(
      'should_fail_with_the_server_message_when_the_chat_is_unknown',
      () async {
        final api = FakeCommunityApi(chats: [chat]);
        final provider = chatMessagesProvider(99);
        final container = containerFor(api)..listen(provider, (_, _) {});

        await expectLater(
          container.read(provider.future),
          throwsA(
            isA<ApiException>()
                .having((e) => e.statusCode, 'status', 404)
                .having((e) => e.message, 'message', 'Чат 99 не найден'),
          ),
        );
      },
    );

    test('should_start_from_the_latest_messages_again_after_a_retry', () async {
      final api = FakeCommunityApi(
        chats: [chat],
        messages: {
          1: [messageOf(10), messageOf(11)],
        },
      )..messagesError = const ApiException(message: 'Нет соединения');
      final provider = chatMessagesProvider(1);
      final container = containerFor(api)..listen(provider, (_, _) {});
      await expectLater(
        container.read(provider.future),
        throwsA(isA<ApiException>()),
      );
      api.messagesError = null;

      container.invalidate(provider);
      final messages = await container.read(provider.future);
      api.incoming(1, 'Новое');
      await container.read(provider.notifier).poll();

      expect(messages.map((m) => m.id), [10, 11]);
      expect(api.messagesCalls.last.after, 11);
      expect(container.read(provider).requireValue, hasLength(3));
    });
  });

  group('currentUserIdProvider', () {
    test('should_be_the_id_of_the_signed_in_user', () {
      final container = containerFor(FakeCommunityApi())
        ..listen(currentUserIdProvider, (_, _) {});

      expect(container.read(currentUserIdProvider), FakeCommunityApi.myId);
    });

    test('should_be_null_when_nobody_is_signed_in', () {
      final container = ProviderContainer.test(
        overrides: [authProvider.overrideWith(_SignedOut.new)],
      )..listen(currentUserIdProvider, (_, _) {});

      expect(container.read(currentUserIdProvider), isNull);
    });
  });
}
