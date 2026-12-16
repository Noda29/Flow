import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/async_state_view.dart';
import '../application/community_providers.dart';
import '../data/models/chat.dart';
import 'conversation_screen.dart';
import 'widgets/chat_tile.dart';
import 'widgets/community_snack_bar.dart';

/// «Чаты»: the chat of the student's group and the personal ones, the most
/// recently active first, each with the number of unread messages. The list
/// asks the server again every few seconds while it is the screen in front,
/// and when the student comes back from a conversation.
class CommunityScreen extends ConsumerStatefulWidget {
  const CommunityScreen({super.key});

  @override
  ConsumerState<CommunityScreen> createState() => _CommunityScreenState();
}

class _CommunityScreenState extends ConsumerState<CommunityScreen> {
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    _timer = Timer.periodic(communityPollInterval, (_) => _poll());
  }

  /// Does nothing while a conversation (or anything else) covers the list, or
  /// while the list is still loading for the first time.
  void _poll() {
    if (!mounted || !(ModalRoute.of(context)?.isCurrent ?? true)) return;
    if (ref.read(chatsProvider).isLoading) return;
    unawaited(ref.read(chatsProvider.notifier).refresh());
  }

  Future<void> _open(Chat chat) async {
    await Navigator.of(context).push(ConversationScreen.route(chat));
    if (mounted) unawaited(ref.read(chatsProvider.notifier).refresh());
  }

  Future<void> _pullToRefresh() async {
    final messenger = ScaffoldMessenger.of(context);
    final updated = await ref.read(chatsProvider.notifier).refresh();
    if (!updated) showCommunityMessage(messenger, 'Не удалось обновить чаты');
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Чаты')),
      body: AsyncStateView<List<Chat>>(
        value: ref.watch(chatsProvider),
        isEmpty: (chats) => chats.isEmpty,
        emptyTitle: 'Чатов пока нет',
        emptyMessage: 'Чат вашей группы появится здесь.',
        emptyIcon: Icons.forum_outlined,
        onRetry: () => ref.invalidate(chatsProvider),
        data: (chats) => RefreshIndicator(
          onRefresh: _pullToRefresh,
          child: ListView.separated(
            physics: const AlwaysScrollableScrollPhysics(),
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
            itemCount: chats.length,
            separatorBuilder: (_, _) => const SizedBox(height: 12),
            itemBuilder: (context, index) {
              final chat = chats[index];
              return ChatTile(
                key: ValueKey('chat.${chat.id}'),
                chat: chat,
                onOpen: () => _open(chat),
              );
            },
          ),
        ),
      ),
    );
  }
}
