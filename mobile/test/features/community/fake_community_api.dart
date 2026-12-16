import 'dart:async';
import 'dart:math' as math;

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/auth/auth_state.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/features/community/data/community_api.dart';
import 'package:flow_mobile/features/community/data/models/chat.dart';
import 'package:flow_mobile/features/community/data/models/chat_kind.dart';
import 'package:flow_mobile/features/community/data/models/chat_message.dart';

/// Today at [hour]:[minute] (local time): shown as `HH:mm` whatever day the
/// tests run on.
DateTime todayAt(int hour, [int minute = 0]) {
  final now = DateTime.now();
  return DateTime(now.year, now.month, now.day, hour, minute);
}

/// A chat of the list; [title] defaults to a group code.
Chat chatOf(
  int id, {
  String? title,
  ChatKind kind = ChatKind.group,
  String? lastMessage,
  DateTime? lastMessageAt,
  int unread = 0,
}) => Chat(
  id: id,
  kind: kind,
  title: title ?? 'Д-23-$id',
  lastMessage: lastMessage,
  lastMessageAt: lastMessageAt,
  unread: unread,
);

/// A message of somebody else (author 5) unless [authorId] says otherwise.
ChatMessage messageOf(
  int id, {
  int chatId = 1,
  int authorId = FakeCommunityApi.otherId,
  String authorName = FakeCommunityApi.otherName,
  String? body,
  DateTime? createdAt,
}) => ChatMessage(
  id: id,
  chatId: chatId,
  authorId: authorId,
  authorName: authorName,
  body: body ?? 'Сообщение $id',
  createdAt: createdAt ?? todayAt(12, 30),
);

/// Signed-in user without a network: replaces the real [AuthNotifier].
class FakeAuth extends AuthNotifier {
  FakeAuth(this._user);

  final User _user;

  @override
  AuthState build() => Authenticated(_user);
}

User studentUser({int id = FakeCommunityApi.myId}) => User(
  id: id,
  email: 'student@flow.edu',
  fullName: FakeCommunityApi.myName,
  role: UserRole.student,
);

/// CommunityApi without HTTP: an in-memory backend that behaves like the real
/// one: **reading messages marks the chat read** (its `unread` becomes 0),
/// `after` returns only newer messages, a chat that does not exist is 404.
///
/// * `*Error` is thrown by the call (after its gate, if any);
/// * `*Gate` holds the call until the completer completes;
/// * `chatsCalls` / `messagesCalls` / `sent` list what the screens asked for.
class FakeCommunityApi implements CommunityApi {
  FakeCommunityApi({List<Chat>? chats, Map<int, List<ChatMessage>>? messages})
    : chatList = [...?chats],
      _messages = {
        for (final entry
            in (messages ?? const <int, List<ChatMessage>>{}).entries)
          entry.key: [...entry.value],
      };

  /// The signed-in student and one other person of the group.
  static const int myId = 4;
  static const String myName = 'Тимур Асанов';
  static const int otherId = 5;
  static const String otherName = 'Айдар Мамытов';

  /// What `GET /chats` returns, in this order.
  List<Chat> chatList;
  final Map<int, List<ChatMessage>> _messages;

  Object? chatsError;
  Object? messagesError;
  Object? sendError;

  Completer<void>? chatsGate;
  Completer<void>? messagesGate;
  Completer<void>? sendGate;

  int chatsCalls = 0;
  final List<({int chatId, int? after, int limit})> messagesCalls = [];
  final List<({int chatId, String body})> sent = [];

  int _nextId = 1000;

  /// The messages the server holds for the chat, oldest first.
  List<ChatMessage> messagesOf(int chatId) =>
      List.unmodifiable(_messages[chatId] ?? const <ChatMessage>[]);

  /// Somebody else writes to [chatId] while the student is away or reading.
  ChatMessage incoming(
    int chatId,
    String body, {
    int authorId = otherId,
    String authorName = otherName,
    DateTime? at,
  }) {
    final message = ChatMessage(
      id: _nextId++,
      chatId: chatId,
      authorId: authorId,
      authorName: authorName,
      body: body,
      createdAt: at ?? todayAt(12, 31),
    );
    _store(message, unreadDelta: 1);
    return message;
  }

  void _store(ChatMessage message, {required int unreadDelta}) {
    (_messages[message.chatId] ??= []).add(message);
    chatList = [
      for (final chat in chatList)
        if (chat.id == message.chatId)
          Chat(
            id: chat.id,
            kind: chat.kind,
            title: chat.title,
            lastMessage: message.body,
            lastMessageAt: message.createdAt,
            unread: chat.unread + unreadDelta,
          )
        else
          chat,
    ];
  }

  void _markRead(int chatId) {
    chatList = [
      for (final chat in chatList)
        chat.id == chatId ? chat.copyWith(unread: 0) : chat,
    ];
  }

  void _requireChat(int chatId) {
    if (!chatList.any((chat) => chat.id == chatId)) {
      throw ApiException(message: 'Чат $chatId не найден', statusCode: 404);
    }
  }

  @override
  Future<List<Chat>> chats() async {
    chatsCalls++;
    if (chatsGate != null) await chatsGate!.future;
    if (chatsError != null) throw chatsError!;
    return List.of(chatList);
  }

  @override
  Future<List<ChatMessage>> messages(
    int chatId, {
    int? after,
    int limit = CommunityApi.messagesLimit,
  }) async {
    messagesCalls.add((chatId: chatId, after: after, limit: limit));
    if (messagesGate != null) await messagesGate!.future;
    if (messagesError != null) throw messagesError!;
    _requireChat(chatId);
    final all = _messages[chatId] ?? const <ChatMessage>[];
    final found = after == null
        ? all.skip(math.max(0, all.length - limit)).toList()
        : all.where((message) => message.id > after).take(limit).toList();
    if (found.isNotEmpty) _markRead(chatId);
    return found;
  }

  @override
  Future<ChatMessage> send(int chatId, String body) async {
    sent.add((chatId: chatId, body: body));
    if (sendGate != null) await sendGate!.future;
    if (sendError != null) throw sendError!;
    _requireChat(chatId);
    final message = ChatMessage(
      id: _nextId++,
      chatId: chatId,
      authorId: myId,
      authorName: myName,
      body: body,
      createdAt: todayAt(12, 32),
    );
    _store(message, unreadDelta: 0);
    return message;
  }
}
