import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/widgets/async_state_view.dart';
import '../../../core/widgets/flow_button.dart';
import '../application/notifications_providers.dart';
import 'widgets/notification_tile.dart';

/// «Уведомления»: newest first, filter «Все / Непрочитанные» (`unreadOnly`),
/// pages of 20 with «Показать ещё», mark one or all as read.
class NotificationsScreen extends ConsumerWidget {
  const NotificationsScreen({super.key});

  static const Key allFilter = Key('notifications.filter.all');
  static const Key unreadFilter = Key('notifications.filter.unread');
  static const Key readAllButton = Key('notifications.readAll');
  static const Key loadMoreButton = Key('notifications.loadMore');

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final unreadOnly = ref.watch(unreadOnlyProvider);
    final unreadCount = ref.watch(unreadCountProvider);
    final count = unreadCount.hasValue ? unreadCount.requireValue : 0;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Уведомления'),
        actions: [
          if (count > 0)
            TextButton(
              key: readAllButton,
              onPressed: () => _run(
                context,
                () => ref.read(notificationsProvider.notifier).markAllRead(),
              ),
              child: const Text('Прочитать все'),
            ),
          const SizedBox(width: 8),
        ],
      ),
      body: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 4, 16, 8),
            child: Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                _FilterButton(
                  key: allFilter,
                  label: 'Все',
                  selected: !unreadOnly,
                  onPressed: () =>
                      ref.read(unreadOnlyProvider.notifier).set(false),
                ),
                _FilterButton(
                  key: unreadFilter,
                  label: count > 0 ? 'Непрочитанные · $count' : 'Непрочитанные',
                  selected: unreadOnly,
                  onPressed: () =>
                      ref.read(unreadOnlyProvider.notifier).set(true),
                ),
              ],
            ),
          ),
          Expanded(
            child: RefreshIndicator(
              onRefresh: () => _refresh(ref),
              child: _Body(unreadOnly: unreadOnly),
            ),
          ),
        ],
      ),
    );
  }

  static Future<void> _refresh(WidgetRef ref) async {
    ref
      ..invalidate(notificationsProvider)
      ..invalidate(unreadCountProvider);
    try {
      await ref.read(notificationsProvider.future);
    } catch (_) {
      // The error state is shown by the list itself.
    }
  }
}

/// Runs a mutation and shows its error in a SnackBar.
Future<void> _run(BuildContext context, Future<void> Function() action) async {
  final messenger = ScaffoldMessenger.of(context);
  try {
    await action();
  } catch (error) {
    messenger.showSnackBar(
      SnackBar(
        content: Text(
          ApiException.messageOf(
            error,
            fallback: 'Не удалось обновить уведомления',
          ),
        ),
      ),
    );
  }
}

class _FilterButton extends StatelessWidget {
  const _FilterButton({
    super.key,
    required this.label,
    required this.selected,
    required this.onPressed,
  });

  final String label;
  final bool selected;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => Semantics(
    selected: selected,
    child: FlowButton(
      label: label,
      size: FlowButtonSize.sm,
      variant: selected ? FlowButtonVariant.primary : FlowButtonVariant.outline,
      onPressed: onPressed,
    ),
  );
}

class _Body extends ConsumerWidget {
  const _Body({required this.unreadOnly});

  final bool unreadOnly;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final value = ref.watch(notificationsProvider);

    if (value.hasValue) {
      final feed = value.requireValue;
      if (feed.items.isEmpty) {
        return _FullHeight(
          child: EmptyView(
            title: unreadOnly ? 'Непрочитанных нет' : 'Уведомлений нет',
            message: unreadOnly ? 'Вы всё прочитали.' : null,
            icon: Icons.notifications_off_outlined,
          ),
        );
      }
      final notifier = ref.read(notificationsProvider.notifier);
      return ListView.separated(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 24),
        itemCount: feed.items.length + 1,
        separatorBuilder: (_, _) => const SizedBox(height: 8),
        itemBuilder: (context, i) {
          if (i == feed.items.length) return _Footer(feed: feed);
          final n = feed.items[i];
          return NotificationTile(
            key: ValueKey('notification.${n.id}'),
            notification: n,
            onMarkRead: () => _run(context, () => notifier.markRead(n.id)),
          );
        },
      );
    }
    if (value.hasError) {
      return _FullHeight(
        child: ErrorView(
          message: ApiException.messageOf(
            value.error,
            fallback: 'Не удалось загрузить уведомления',
          ),
          onRetry: () => ref.invalidate(notificationsProvider),
        ),
      );
    }
    return const LoadingView(rows: 5, rowHeight: 76);
  }
}

/// «Показать ещё» while there are more pages; its error stays under the list.
class _Footer extends ConsumerWidget {
  const _Footer({required this.feed});

  final NotificationsFeed feed;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    if (!feed.hasNext) return const SizedBox.shrink();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (feed.loadMoreError != null)
          Padding(
            padding: const EdgeInsets.only(bottom: 8),
            child: Text(
              feed.loadMoreError!,
              textAlign: TextAlign.center,
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: AppColors.danger),
            ),
          ),
        FlowButton(
          key: NotificationsScreen.loadMoreButton,
          label: 'Показать ещё',
          variant: FlowButtonVariant.soft,
          loading: feed.loadingMore,
          expand: true,
          onPressed: () => ref.read(notificationsProvider.notifier).loadMore(),
        ),
      ],
    );
  }
}

/// Empty and error states fill the screen but stay scrollable, so
/// pull-to-refresh works on them too.
class _FullHeight extends StatelessWidget {
  const _FullHeight({required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, constraints) => ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        children: [
          ConstrainedBox(
            constraints: BoxConstraints(minHeight: constraints.maxHeight),
            child: Center(child: child),
          ),
        ],
      ),
    );
  }
}
