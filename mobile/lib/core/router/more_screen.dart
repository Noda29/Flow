import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../auth/auth_notifier.dart';
import '../auth/user.dart';
import '../theme/app_colors.dart';
import '../widgets/flow_button.dart';
import '../widgets/flow_card.dart';
import 'app_routes.dart';

class _MoreItem {
  const _MoreItem(this.path, this.label, this.icon, [this.area]);

  final String path;
  final String label;
  final IconData icon;
  final AppArea? area;
}

const List<_MoreItem> _items = [
  _MoreItem(
    AppRoutes.assistant,
    'Помощник Флоу',
    Icons.auto_awesome_outlined,
    AppArea.assistant,
  ),
  _MoreItem(AppRoutes.notes, 'Заметки', Icons.lightbulb_outline),
  _MoreItem(AppRoutes.feed, 'Лента', Icons.dynamic_feed_outlined),
  _MoreItem(AppRoutes.community, 'Чаты', Icons.forum_outlined),
  _MoreItem(AppRoutes.calendar, 'Календарь', Icons.calendar_month_outlined),
  _MoreItem(AppRoutes.notifications, 'Уведомления', Icons.notifications_none),
  _MoreItem(AppRoutes.profile, 'Профиль', Icons.person_outline),
];

/// «Ещё»: the signed-in user, links to secondary screens and «Выйти».
class MoreScreen extends ConsumerWidget {
  const MoreScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final user = ref.watch(authProvider).user;
    final role = user?.role ?? UserRole.unknown;
    final text = Theme.of(context).textTheme;
    final items = [
      for (final item in _items)
        if (item.area == null || role.canAccess(item.area!)) item,
    ];

    return Scaffold(
      appBar: AppBar(title: const Text('Ещё')),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
        children: [
          if (user != null)
            FlowCard(
              onTap: () => context.go(AppRoutes.profile),
              child: Row(
                children: [
                  CircleAvatar(
                    radius: 24,
                    backgroundColor: AppColors.primarySoft,
                    foregroundColor: AppColors.primary,
                    child: Text(user.initial, style: text.titleMedium),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          user.fullName,
                          style: text.titleMedium,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                        Text(user.role.label, style: text.bodySmall),
                      ],
                    ),
                  ),
                  const Icon(
                    Icons.chevron_right,
                    color: AppColors.mutedForeground,
                  ),
                ],
              ),
            ),
          const SizedBox(height: 16),
          FlowCard(
            padding: const EdgeInsets.symmetric(vertical: 8),
            child: Column(
              children: [
                for (final item in items)
                  ListTile(
                    leading: Icon(item.icon),
                    title: Text(item.label, style: text.bodyLarge),
                    trailing: const Icon(
                      Icons.chevron_right,
                      color: AppColors.mutedForeground,
                    ),
                    onTap: () => context.go(item.path),
                  ),
              ],
            ),
          ),
          const SizedBox(height: 24),
          FlowButton(
            label: 'Выйти',
            icon: Icons.logout,
            variant: FlowButtonVariant.outline,
            expand: true,
            onPressed: () => ref.read(authProvider.notifier).logout(),
          ),
        ],
      ),
    );
  }
}
