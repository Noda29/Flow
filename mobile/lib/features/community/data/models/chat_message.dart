import 'chat_json.dart';

/// `MessageResponse` of the chat endpoints: one message of a conversation.
class ChatMessage {
  const ChatMessage({
    required this.id,
    required this.chatId,
    required this.authorId,
    required this.authorName,
    required this.body,
    this.createdAt,
  });

  /// What a message shows as the author when the server has no name for them.
  static const String unknownAuthor = 'Участник';

  /// Grows with time inside a chat: the order of messages and the cursor of
  /// `GET .../messages?after=`.
  final int id;
  final int chatId;
  final int authorId;
  final String authorName;
  final String body;
  final DateTime? createdAt;

  factory ChatMessage.fromJson(Map<String, dynamic> json) => ChatMessage(
    id: (json['id'] as num?)?.toInt() ?? 0,
    chatId: (json['chatId'] as num?)?.toInt() ?? 0,
    authorId: (json['authorId'] as num?)?.toInt() ?? 0,
    authorName: nonBlank(json['authorName']) ?? unknownAuthor,
    body: json['body'] as String? ?? '',
    createdAt: parseInstant(json['createdAt']),
  );
}
