import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/async_state_view.dart';
import '../application/community_providers.dart';
import '../data/models/chat.dart';
import '../data/models/chat_message.dart';
import 'widgets/message_bubble.dart';
import 'widgets/message_composer.dart';

/// One chat: the messages (the newest at the bottom), the field to write a
/// new one. Opening it reads the messages, which clears the chat's unread
/// counter; new messages of other people arrive by polling every few seconds.
class ConversationScreen extends ConsumerStatefulWidget {
  const ConversationScreen({super.key, required this.chat});

  /// Which chat to show; the list passes the one it has (title, kind).
  final Chat chat;

  static Route<void> route(Chat chat) =>
      MaterialPageRoute<void>(builder: (_) => ConversationScreen(chat: chat));

  @override
  ConsumerState<ConversationScreen> createState() => _ConversationScreenState();
}

class _ConversationScreenState extends ConsumerState<ConversationScreen> {
  final ScrollController _scroll = ScrollController();
  Timer? _timer;

  int get _chatId => widget.chat.id;

  @override
  void initState() {
    super.initState();
    _timer = Timer.periodic(
      communityPollInterval,
      (_) => unawaited(ref.read(chatMessagesProvider(_chatId).notifier).poll()),
    );
  }

  Future<void> _send(String text) async {
    await ref.read(chatMessagesProvider(_chatId).notifier).send(text);
    // The list is upside down: offset 0 is the newest message.
    if (mounted && _scroll.hasClients && _scroll.offset > 0) {
      unawaited(
        _scroll.animateTo(
          0,
          duration: const Duration(milliseconds: 200),
          curve: Curves.easeOut,
        ),
      );
    }
  }

  @override
  void dispose() {
    _timer?.cancel();
    _scroll.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final messages = ref.watch(chatMessagesProvider(_chatId));
    final myId = ref.watch(currentUserIdProvider);

    // The first successful read of the messages has cleared the badge of this
    // chat on the server: clear it in the list as well.
    ref.listen(chatMessagesProvider(_chatId), (previous, next) {
      if (next.hasValue && !(previous?.hasValue ?? false)) {
        ref.read(chatsProvider.notifier).markRead(_chatId);
      }
    });

    return Scaffold(
      appBar: AppBar(
        title: Text(
          widget.chat.title,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
        ),
      ),
      body: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Expanded(
            child: AsyncStateView<List<ChatMessage>>(
              value: messages,
              isEmpty: (list) => list.isEmpty,
              emptyTitle: 'Сообщений пока нет',
              emptyMessage: 'Напишите первым.',
              emptyIcon: Icons.chat_bubble_outline,
              onRetry: () => ref.invalidate(chatMessagesProvider(_chatId)),
              data: (list) => ListView.builder(
                reverse: true,
                controller: _scroll,
                keyboardDismissBehavior:
                    ScrollViewKeyboardDismissBehavior.onDrag,
                padding: const EdgeInsets.fromLTRB(12, 4, 12, 12),
                itemCount: list.length,
                itemBuilder: (context, index) {
                  // Index 0 is the bottom of the screen: the newest message.
                  final message = list[list.length - 1 - index];
                  return Padding(
                    padding: const EdgeInsets.only(top: 8),
                    child: MessageBubble(
                      key: MessageBubble.keyOf(message.id),
                      message: message,
                      mine: message.authorId == myId,
                    ),
                  );
                },
              ),
            ),
          ),
          if (messages.hasValue) MessageComposer(onSend: _send),
        ],
      ),
    );
  }
}
