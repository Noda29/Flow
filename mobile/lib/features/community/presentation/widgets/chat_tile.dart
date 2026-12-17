import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../data/models/chat.dart';
import '../../data/models/chat_kind.dart';
import '../community_format.dart';
import 'chat_avatar.dart';

/// A chat in the list: avatar, title, the time and the start of the newest
/// message, «Личный» for a personal chat and the unread counter.
class ChatTile extends StatelessWidget {
  const ChatTile({super.key, required this.chat, required this.onOpen});

  static Key unreadKey(int chatId) => Key('chat.unread.$chatId');

  final Chat chat;
  final VoidCallback onOpen;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final time = formatChatTime(chat.lastMessageAt);

    final card = FlowCard(
      onTap: onOpen,
      padding: const EdgeInsets.all(12),
      child: Row(
        children: [
          ChatAvatar(title: chat.title),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Flexible(
                      child: Text(
                        chat.title,
                        style: text.titleSmall,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                      ),
                    ),
                    if (chat.kind == ChatKind.direct)
                      const Padding(
                        padding: EdgeInsets.only(left: 8),
                        child: FlowBadge(label: 'Личный'),
                      ),
                  ],
                ),
                const SizedBox(height: 2),
                Text(
                  chat.lastMessage ?? 'Сообщений пока нет',
                  style: text.bodySmall?.copyWith(
                    color: AppColors.mutedForeground,
                  ),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ],
            ),
          ),
          // The time over the counter, as in messengers: neither can push the
          // title out of the card on a narrow phone.
          if (time.isNotEmpty || chat.unread > 0)
            Padding(
              padding: const EdgeInsets.only(left: 8),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.end,
                children: [
                  if (time.isNotEmpty) Text(time, style: text.bodySmall),
                  if (chat.unread > 0)
                    Padding(
                      padding: const EdgeInsets.only(top: 4),
                      child: UnreadBadge(
                        key: unreadKey(chat.id),
                        count: chat.unread,
                      ),
                    ),
                ],
              ),
            ),
        ],
      ),
    );
    // A screen reader calls the chat a button: FlowCard itself does not say
    // that it can be pressed.
    return Semantics(container: true, button: true, child: card);
  }
}

/// The round counter of unread messages (`99+` for a hundred and more).
class UnreadBadge extends StatelessWidget {
  const UnreadBadge({super.key, required this.count});

  final int count;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      label: 'Непрочитанных: $count',
      excludeSemantics: true,
      child: DecoratedBox(
        decoration: const ShapeDecoration(
          color: AppColors.primary,
          shape: StadiumBorder(),
        ),
        child: ConstrainedBox(
          constraints: const BoxConstraints(minWidth: 24, minHeight: 24),
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 7),
            child: Center(
              widthFactor: 1,
              child: Text(
                count > 99 ? '99+' : '$count',
                maxLines: 1,
                style: Theme.of(context).textTheme.labelSmall?.copyWith(
                  color: AppColors.primaryForeground,
                  fontWeight: FontWeight.w700,
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
