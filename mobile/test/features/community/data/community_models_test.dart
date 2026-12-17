import 'package:flow_mobile/features/community/data/models/chat.dart';
import 'package:flow_mobile/features/community/data/models/chat_kind.dart';
import 'package:flow_mobile/features/community/data/models/chat_message.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('Chat', () {
    test('should_parse_every_field_when_the_chat_is_full', () {
      final chat = Chat.fromJson({
        'id': 7,
        'kind': 'GROUP',
        'title': 'Д-23-2',
        'lastMessage': 'Завтра пары не будет',
        'lastMessageAt': '2026-12-15T10:30:00Z',
        'unread': 3,
      });

      expect(chat.id, 7);
      expect(chat.kind, ChatKind.group);
      expect(chat.title, 'Д-23-2');
      expect(chat.lastMessage, 'Завтра пары не будет');
      expect(chat.lastMessageAt, DateTime.utc(2026, 12, 15, 10, 30).toLocal());
      expect(chat.unread, 3);
    });

    test('should_use_defaults_when_a_chat_has_no_messages_yet', () {
      final chat = Chat.fromJson({
        'id': 1,
        'kind': 'DIRECT',
        'title': 'Айдар Мамытов',
        'lastMessage': null,
        'lastMessageAt': null,
      });

      expect(chat.kind, ChatKind.direct);
      expect(chat.lastMessage, isNull);
      expect(chat.lastMessageAt, isNull);
      expect(chat.unread, 0);
    });

    test('should_name_a_chat_without_a_title_and_read_blank_text_as_none', () {
      final chat = Chat.fromJson({
        'id': 1,
        'kind': 'GROUP',
        'title': '  ',
        'lastMessage': '',
      });

      expect(chat.title, Chat.untitled);
      expect(chat.lastMessage, isNull);
    });

    test('should_read_a_kind_this_version_does_not_know_as_unknown', () {
      expect(ChatKind.parse('CHANNEL'), ChatKind.unknown);
      expect(ChatKind.parse(null), ChatKind.unknown);
      expect(ChatKind.parse('GROUP'), ChatKind.group);
      expect(ChatKind.parse('DIRECT'), ChatKind.direct);
    });

    test('should_change_only_the_counter_when_it_is_copied', () {
      final chat = Chat.fromJson({
        'id': 7,
        'kind': 'DIRECT',
        'title': 'Айдар',
        'lastMessage': 'Привет',
        'lastMessageAt': '2026-12-15T10:30:00Z',
        'unread': 5,
      });

      final read = chat.copyWith(unread: 0);

      expect(read.unread, 0);
      expect(read.id, chat.id);
      expect(read.kind, chat.kind);
      expect(read.title, chat.title);
      expect(read.lastMessage, chat.lastMessage);
      expect(read.lastMessageAt, chat.lastMessageAt);
      expect(chat.copyWith().unread, 5);
    });
  });

  group('ChatMessage', () {
    test('should_parse_every_field_when_the_message_is_full', () {
      final message = ChatMessage.fromJson({
        'id': 101,
        'chatId': 7,
        'authorId': 5,
        'authorName': 'Айдар Мамытов',
        'body': 'Привет!',
        'createdAt': '2026-12-15T10:31:00Z',
      });

      expect(message.id, 101);
      expect(message.chatId, 7);
      expect(message.authorId, 5);
      expect(message.authorName, 'Айдар Мамытов');
      expect(message.body, 'Привет!');
      expect(message.createdAt, DateTime.utc(2026, 12, 15, 10, 31).toLocal());
    });

    test('should_use_a_neutral_name_when_the_author_is_unknown', () {
      final message = ChatMessage.fromJson({
        'id': 1,
        'chatId': 1,
        'authorId': 9,
        'authorName': null,
        'body': 'Текст',
      });

      expect(message.authorName, ChatMessage.unknownAuthor);
      expect(message.createdAt, isNull);
    });

    test('should_keep_line_breaks_and_spaces_of_the_text', () {
      final message = ChatMessage.fromJson({
        'id': 1,
        'chatId': 1,
        'authorId': 9,
        'authorName': 'A',
        'body': 'Первая строка\n  вторая',
      });

      expect(message.body, 'Первая строка\n  вторая');
    });

    test('should_read_a_missing_text_as_empty', () {
      final message = ChatMessage.fromJson({
        'id': 1,
        'chatId': 1,
        'authorId': 9,
        'authorName': 'A',
        'body': null,
      });

      expect(message.body, '');
    });
  });
}
