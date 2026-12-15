import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../application/assistant_providers.dart';
import '../../data/models/assistant_command.dart';
import '../../data/models/risk.dart';
import 'assistant_widgets.dart';
import 'fresh_state_view.dart';

/// «Что умеет Флоу»: command buttons and the assistant's last answer.
class CommandsCard extends ConsumerWidget {
  const CommandsCard({super.key});

  static Key commandKey(String id) => Key('assistant.command.$id');
  static const Key replyKey = Key('assistant.reply');
  static const Key errorKey = Key('assistant.commandError');

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final command = ref.watch(assistantCommandProvider);
    final text = Theme.of(context).textTheme;

    return FlowCard(
      title: 'Что умеет Флоу',
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          FreshStateView<List<AssistantCommand>>(
            value: ref.watch(assistantCommandsProvider),
            isEmpty: (commands) => commands.isEmpty,
            emptyTitle: 'Команд пока нет',
            emptyIcon: Icons.auto_awesome_outlined,
            onRetry: () => ref.invalidate(assistantCommandsProvider),
            loading: const CardSkeleton(rows: 2, rowHeight: 40),
            data: (commands) => Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                for (final (i, c) in commands.indexed) ...[
                  if (i > 0) const SizedBox(height: 10),
                  FlowButton(
                    key: commandKey(c.id),
                    label: c.title,
                    icon: Icons.auto_awesome,
                    variant: FlowButtonVariant.soft,
                    expand: true,
                    loading: command.runningId == c.id,
                    onPressed: command.isRunning
                        ? null
                        : () => ref
                              .read(assistantCommandProvider.notifier)
                              .run(c),
                  ),
                  if (c.description != null && c.description!.isNotEmpty)
                    Padding(
                      padding: const EdgeInsets.only(top: 4, left: 4),
                      child: Text(c.description!, style: text.bodySmall),
                    ),
                ],
              ],
            ),
          ),
          if (command.error != null) ...[
            const SizedBox(height: 12),
            Semantics(
              liveRegion: true,
              child: Text(
                command.error!,
                key: errorKey,
                style: text.bodyMedium?.copyWith(color: AppColors.danger),
              ),
            ),
          ],
          if (command.reply != null) ...[
            const SizedBox(height: 12),
            _ReplyView(command.reply!, key: replyKey),
          ],
        ],
      ),
    );
  }
}

class _ReplyView extends StatelessWidget {
  const _ReplyView(this.reply, {super.key});

  final AssistantReply reply;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Semantics(
      liveRegion: true,
      label: 'Ответ Флоу',
      child: DecoratedBox(
        decoration: const BoxDecoration(
          color: AppColors.primarySoft,
          borderRadius: AppRadii.cardRadius,
        ),
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(reply.message, style: text.titleSmall),
              for (final item in reply.items) ...[
                const SizedBox(height: 8),
                SurfaceRow(child: _ReplyItemView(item)),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

class _ReplyItemView extends StatelessWidget {
  const _ReplyItemView(this.item);

  final ReplyItem item;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final tag = item.tag;
    final level = RiskLevel.tryParse(tag);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          item.title,
          style: text.bodyMedium?.copyWith(fontWeight: FontWeight.w600),
          maxLines: 2,
          overflow: TextOverflow.ellipsis,
        ),
        if (item.detail != null && item.detail!.isNotEmpty)
          Text(item.detail!, style: text.bodySmall),
        if (tag != null && tag.isNotEmpty) ...[
          const SizedBox(height: 4),
          if (level != null) RiskBadge(level) else FlowBadge(label: tag),
        ],
      ],
    );
  }
}
