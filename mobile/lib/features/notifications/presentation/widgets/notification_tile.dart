import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../data/models/flow_notification.dart';

/// Icon and badge tone of a notification type (HIGH_RISK and DEADLINE_SOON
/// are red); an unknown type (null) gets a neutral bell.
({IconData icon, FlowTone tone}) notificationStyle(NotificationType? type) =>
    switch (type) {
      NotificationType.newTask => (
        icon: Icons.assignment_outlined,
        tone: FlowTone.violet,
      ),
      NotificationType.workSubmitted => (
        icon: Icons.upload_file_outlined,
        tone: FlowTone.orange,
      ),
      NotificationType.workAccepted => (
        icon: Icons.check_circle_outline,
        tone: FlowTone.green,
      ),
      NotificationType.workReturned => (
        icon: Icons.undo,
        tone: FlowTone.orange,
      ),
      NotificationType.highRisk => (
        icon: Icons.warning_amber_rounded,
        tone: FlowTone.red,
      ),
      NotificationType.taskGraded => (
        icon: Icons.grade_outlined,
        tone: FlowTone.green,
      ),
      NotificationType.deadlineSoon => (icon: Icons.alarm, tone: FlowTone.red),
      NotificationType.newMessage => (
        icon: Icons.chat_bubble_outline,
        tone: FlowTone.violet,
      ),
      NotificationType.newComment => (
        icon: Icons.mode_comment_outlined,
        tone: FlowTone.violet,
      ),
      null => (icon: Icons.notifications_none, tone: FlowTone.gray),
    };

/// `15 дек., 09:30`. Created once on first use (after main.dart has set the
/// `ru` locale), not on every build.
final DateFormat _createdFormat = DateFormat('d MMM, HH:mm');

/// One notification. Unread ones have a violet tint, a dot and a «read»
/// button; an unread HIGH_RISK one also gets a red border.
class NotificationTile extends StatelessWidget {
  const NotificationTile({
    super.key,
    required this.notification,
    required this.onMarkRead,
    this.marking = false,
  });

  static Key markReadKey(int id) => Key('notification.read.$id');
  static Key markingKey(int id) => Key('notification.marking.$id');

  final FlowNotification notification;
  final VoidCallback onMarkRead;

  /// The «read» request is in flight: taps are ignored until it ends.
  final bool marking;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final n = notification;
    final unread = !n.read;
    final style = notificationStyle(n.type);
    final created = n.createdAt;

    return Semantics(
      label: unread ? 'Новое' : null,
      child: Material(
        color: unread ? AppColors.primarySoft : AppColors.surface,
        shape: RoundedRectangleBorder(
          borderRadius: AppRadii.controlRadius,
          side: unread && n.isImportant
              ? const BorderSide(color: AppColors.danger, width: 1.5)
              : BorderSide.none,
        ),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: unread && !marking ? onMarkRead : null,
          child: Padding(
            padding: const EdgeInsets.fromLTRB(12, 12, 4, 12),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                DecoratedBox(
                  decoration: BoxDecoration(
                    color: unread ? AppColors.surface : style.tone.background,
                    shape: BoxShape.circle,
                  ),
                  child: Padding(
                    padding: const EdgeInsets.all(8),
                    child: Icon(
                      style.icon,
                      size: 20,
                      color: style.tone.foreground,
                    ),
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        n.title,
                        style: text.titleSmall?.copyWith(
                          fontWeight: unread
                              ? FontWeight.w700
                              : FontWeight.w600,
                        ),
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                      ),
                      if (n.body != null && n.body!.isNotEmpty) ...[
                        const SizedBox(height: 2),
                        Text(
                          n.body!,
                          style: text.bodyMedium?.copyWith(
                            color: AppColors.mutedForeground,
                          ),
                          maxLines: 3,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ],
                      const SizedBox(height: 6),
                      Wrap(
                        spacing: 8,
                        runSpacing: 4,
                        crossAxisAlignment: WrapCrossAlignment.center,
                        children: [
                          if (n.type != null)
                            FlowBadge(label: n.type!.label, tone: style.tone),
                          if (created != null)
                            Text(
                              _createdFormat.format(created),
                              style: text.bodySmall,
                            ),
                        ],
                      ),
                    ],
                  ),
                ),
                if (unread && marking)
                  Padding(
                    key: markingKey(n.id),
                    padding: const EdgeInsets.all(14),
                    child: const SizedBox.square(
                      dimension: 20,
                      child: CircularProgressIndicator(strokeWidth: 2),
                    ),
                  )
                else if (unread)
                  IconButton(
                    key: markReadKey(n.id),
                    tooltip: 'Отметить прочитанным',
                    icon: const Icon(Icons.done, color: AppColors.primary),
                    onPressed: onMarkRead,
                  )
                else
                  const SizedBox(width: 8),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
