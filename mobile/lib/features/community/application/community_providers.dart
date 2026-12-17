import 'dart:math' as math;

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/auth/auth_notifier.dart';
import '../data/community_api.dart';
import '../data/models/chat.dart';
import '../data/models/chat_message.dart';

/// No automatic retry: the screen shows ErrorView with «Повторить» at once
/// (and pull-to-refresh does not hang while Riverpod retries in background).
Duration? _noRetry(int retryCount, Object error) => null;

/// How often an open screen asks the server for news: there are no
/// WebSockets, the web page polls every 4 seconds too.
const Duration communityPollInterval = Duration(seconds: 4);

/// The id of the signed-in user: which messages are «mine».
final currentUserIdProvider = Provider.autoDispose<int?>(
  (ref) => ref.watch(authProvider.select((state) => state.user?.id)),
);

/// The chats of the student with their unread counters.
class ChatsNotifier extends AsyncNotifier<List<Chat>> {
  @override
  Future<List<Chat>> build() => ref.read(communityApiProvider).chats();

  /// Reloads the list without a skeleton: the list on screen stays while the
  /// request runs and when it fails (the poll must not flash errors every few
  /// seconds). Returns whether the server answered.
  Future<bool> refresh() async {
    try {
      final chats = await ref.read(communityApiProvider).chats();
      if (!ref.mounted) return false;
      state = AsyncData(chats);
      return true;
    } catch (_) {
      return false;
    }
  }

  /// The chat was opened: the server marks everything in it as read when the
  /// messages are fetched, so its badge goes away at once, before the next
  /// reload of the list confirms it.
  void markRead(int chatId) {
    final current = state.value;
    if (current == null) return;
    if (!current.any((chat) => chat.id == chatId && chat.unread > 0)) return;
    state = AsyncData([
      for (final chat in current)
        chat.id == chatId ? chat.copyWith(unread: 0) : chat,
    ]);
  }
}

final chatsProvider =
    AsyncNotifierProvider.autoDispose<ChatsNotifier, List<Chat>>(
      ChatsNotifier.new,
      retry: _noRetry,
    );

/// The messages of one chat, the oldest first.
///
/// Opening loads the latest ones; [poll] then asks only for the newer ones,
/// like the web page does. A message the student sends is added at once.
class ChatMessagesNotifier extends AsyncNotifier<List<ChatMessage>> {
  ChatMessagesNotifier(this.chatId);

  final int chatId;

  /// The newest message id the server has returned for a **read**: the
  /// `after` of the next poll. A message of the student's own is not counted:
  /// somebody else's message may have been written just before it, and
  /// asking `after=<my message>` would skip it for good.
  int? _cursor;

  bool _polling = false;

  @override
  Future<List<ChatMessage>> build() async {
    _polling = false;
    final messages = await ref.read(communityApiProvider).messages(chatId);
    _cursor = _newestId(messages);
    return _merge(const [], messages);
  }

  /// Asks for the messages newer than the last one read. A poll while the
  /// previous one runs is skipped; a failed poll is not an error to show (the
  /// messages on screen stay, the next poll tries again).
  Future<void> poll() async {
    final current = state.value;
    if (current == null || _polling) return;
    _polling = true;
    try {
      final fresh = await ref
          .read(communityApiProvider)
          .messages(chatId, after: _cursor);
      if (!ref.mounted || fresh.isEmpty) return;
      final newest = _newestId(fresh);
      if (newest != null) _cursor = math.max(_cursor ?? 0, newest);
      state = AsyncData(_merge(state.value ?? current, fresh));
    } catch (_) {
      // Nothing to show: the next poll asks again.
    } finally {
      _polling = false;
    }
  }

  /// Sends [body] (already trimmed by the screen). Throws when the server
  /// refuses, so the screen can keep the text and say why.
  Future<ChatMessage> send(String body) async {
    final message = await ref.read(communityApiProvider).send(chatId, body);
    if (ref.mounted) {
      state = AsyncData(_merge(state.value ?? const [], [message]));
    }
    return message;
  }

  static int? _newestId(List<ChatMessage> messages) => messages.isEmpty
      ? null
      : messages.map((message) => message.id).reduce(math.max);

  /// [current] plus the [added] ones it does not have yet, by id.
  static List<ChatMessage> _merge(
    List<ChatMessage> current,
    List<ChatMessage> added,
  ) {
    final known = {for (final message in current) message.id};
    final fresh = [
      for (final message in added)
        if (known.add(message.id)) message,
    ];
    if (fresh.isEmpty) return current;
    return [...current, ...fresh]..sort((a, b) => a.id.compareTo(b.id));
  }
}

final chatMessagesProvider = AsyncNotifierProvider.autoDispose
    .family<ChatMessagesNotifier, List<ChatMessage>, int>(
      ChatMessagesNotifier.new,
      retry: _noRetry,
    );
