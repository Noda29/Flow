import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import 'models/chat.dart';
import 'models/chat_message.dart';

/// Chats of the group and personal ones. Contract:
/// frontend/src/api/generated/community/community.ts and backend
/// `app.flow.community.api.CommunityController`. A chat the user is not in is
/// «не найден» (404) for everybody; there are no WebSockets: the screens ask
/// for new messages every few seconds.
class CommunityApi {
  const CommunityApi(this._client);

  final ApiClient _client;

  /// The most messages the server returns in one call (it allows 1..100).
  static const int messagesLimit = 100;

  /// `GET /api/community/chats`: group chats and personal ones, the most
  /// recently active first (a chat without messages last), with the number of
  /// unread messages of other people.
  Future<List<Chat>> chats() async =>
      _items(await _client.get('/api/community/chats'))
          .map(Chat.fromJson)
          .toList(growable: false);

  /// `GET /api/community/chats/{id}/messages`: without [after] the latest
  /// [limit] messages, with it only the ones newer than that message id; the
  /// oldest first. **Reading marks the chat as read** up to the newest message
  /// returned, which is what clears its unread badge.
  Future<List<ChatMessage>> messages(
    int chatId, {
    int? after,
    int limit = messagesLimit,
  }) async => _items(
    await _client.get(
      '/api/community/chats/$chatId/messages',
      query: {'limit': limit, 'after': ?after},
    ),
  ).map(ChatMessage.fromJson).toList(growable: false);

  /// `POST /api/community/chats/{id}/messages` (201): the saved message.
  /// The server refuses a blank text and one over 2000 characters.
  Future<ChatMessage> send(int chatId, String body) async {
    final json = await _client.post(
      '/api/community/chats/$chatId/messages',
      body: {'body': body},
    );
    if (json is Map<String, dynamic>) return ChatMessage.fromJson(json);
    throw const ApiException(message: 'Некорректный ответ сервера');
  }

  static Iterable<Map<String, dynamic>> _items(Object? json) {
    if (json is List) return json.whereType<Map<String, dynamic>>();
    throw const ApiException(message: 'Некорректный ответ сервера');
  }
}

final communityApiProvider = Provider<CommunityApi>(
  (ref) => CommunityApi(ref.watch(apiClientProvider)),
);
