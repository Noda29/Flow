import 'chat_json.dart';
import 'chat_kind.dart';

/// `ChatResponse` of `GET /api/community/chats`: a chat in the list.
class Chat {
  const Chat({
    required this.id,
    required this.kind,
    required this.title,
    this.lastMessage,
    this.lastMessageAt,
    this.unread = 0,
  });

  /// What the list calls a chat the server sent without a title.
  static const String untitled = 'Чат';

  final int id;
  final ChatKind kind;

  /// The group's code, or the name of the other person in a personal chat.
  final String title;

  /// The start of the newest message (the backend cuts it to 80 characters);
  /// null while nobody has written.
  final String? lastMessage;
  final DateTime? lastMessageAt;

  /// How many messages of other people the student has not read yet.
  final int unread;

  factory Chat.fromJson(Map<String, dynamic> json) => Chat(
    id: (json['id'] as num?)?.toInt() ?? 0,
    kind: ChatKind.parse(json['kind']),
    title: nonBlank(json['title']) ?? untitled,
    lastMessage: nonBlank(json['lastMessage']),
    lastMessageAt: parseInstant(json['lastMessageAt']),
    unread: (json['unread'] as num?)?.toInt() ?? 0,
  );

  Chat copyWith({int? unread}) => Chat(
    id: id,
    kind: kind,
    title: title,
    lastMessage: lastMessage,
    lastMessageAt: lastMessageAt,
    unread: unread ?? this.unread,
  );
}
