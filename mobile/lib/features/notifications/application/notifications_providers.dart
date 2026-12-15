import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_exception.dart';
import '../data/models/flow_notification.dart';
import '../data/notifications_api.dart';

/// No automatic retry: the screen shows ErrorView with «Повторить» at once
/// (and pull-to-refresh does not hang while Riverpod retries in background).
Duration? _noRetry(int retryCount, Object error) => null;

/// «Все» (false) or «Непрочитанные» (true): sent as `unreadOnly`.
class UnreadOnlyNotifier extends Notifier<bool> {
  @override
  bool build() => false;

  void set(bool unreadOnly) => state = unreadOnly;
}

final unreadOnlyProvider =
    NotifierProvider.autoDispose<UnreadOnlyNotifier, bool>(
      UnreadOnlyNotifier.new,
    );

/// Number of unread notifications (for «Непрочитанные · 3» and «Прочитать все»).
final unreadCountProvider = FutureProvider.autoDispose<int>(
  (ref) => ref.watch(notificationsApiProvider).unreadCount(),
  retry: _noRetry,
);

/// The loaded pages of the list.
class NotificationsFeed {
  const NotificationsFeed({
    required this.items,
    required this.page,
    required this.size,
    required this.total,
    this.loadingMore = false,
    this.loadMoreError,
  });

  final List<FlowNotification> items;

  /// Index of the last loaded page.
  final int page;
  final int size;
  final int total;
  final bool loadingMore;

  /// Error of the last «Показать ещё»; the loaded items stay on screen.
  final String? loadMoreError;

  bool get hasNext => (page + 1) * size < total;

  NotificationsFeed copyWith({
    List<FlowNotification>? items,
    int? page,
    int? total,
    bool loadingMore = false,
    String? loadMoreError,
  }) => NotificationsFeed(
    items: items ?? this.items,
    page: page ?? this.page,
    size: size,
    total: total ?? this.total,
    loadingMore: loadingMore,
    loadMoreError: loadMoreError,
  );
}

/// Paginated list for the current filter; reloads from page 0 when the
/// filter changes. Mutations throw [ApiException] for the screen to show.
class NotificationsNotifier extends AsyncNotifier<NotificationsFeed> {
  NotificationsApi get _api => ref.read(notificationsApiProvider);

  NotificationsFeed? get _current => state.hasValue ? state.requireValue : null;

  @override
  Future<NotificationsFeed> build() async {
    final unreadOnly = ref.watch(unreadOnlyProvider);
    final first = await ref
        .watch(notificationsApiProvider)
        .list(unreadOnly: unreadOnly);
    return NotificationsFeed(
      items: first.items,
      page: first.page,
      size: first.size > 0 ? first.size : NotificationsApi.pageSize,
      total: first.total,
    );
  }

  /// Loads the next page («Показать ещё»).
  Future<void> loadMore() async {
    final current = _current;
    if (current == null || !current.hasNext || current.loadingMore) return;
    state = AsyncData(current.copyWith(loadingMore: true));
    try {
      final next = await _api.list(
        unreadOnly: ref.read(unreadOnlyProvider),
        page: current.page + 1,
        size: current.size,
      );
      if (!ref.mounted) return;
      final latest = _current ?? current;
      final known = {for (final n in latest.items) n.id};
      state = AsyncData(
        latest.copyWith(
          items: [
            ...latest.items,
            ...next.items.where((n) => !known.contains(n.id)),
          ],
          page: next.page,
          total: next.total,
        ),
      );
    } catch (error) {
      if (!ref.mounted) return;
      state = AsyncData(
        (_current ?? current).copyWith(
          loadMoreError: ApiException.messageOf(
            error,
            fallback: 'Не удалось загрузить ещё',
          ),
        ),
      );
    }
  }

  /// Marks one notification read and puts the server's copy into the list.
  Future<void> markRead(int id) async {
    final updated = await _api.markRead(id);
    if (!ref.mounted) return;
    final current = _current;
    if (current != null) {
      state = AsyncData(
        current.copyWith(
          items: [for (final n in current.items) n.id == id ? updated : n],
        ),
      );
    }
    ref.invalidate(unreadCountProvider);
  }

  /// «Прочитать все». In «Непрочитанные» nothing is left to show.
  Future<void> markAllRead() async {
    await _api.markAllRead();
    if (!ref.mounted) return;
    final current = _current;
    if (current != null) {
      state = AsyncData(
        ref.read(unreadOnlyProvider)
            ? current.copyWith(items: const [], page: 0, total: 0)
            : current.copyWith(
                items: [for (final n in current.items) n.markedRead()],
              ),
      );
    }
    ref.invalidate(unreadCountProvider);
  }
}

final notificationsProvider =
    AsyncNotifierProvider.autoDispose<NotificationsNotifier, NotificationsFeed>(
      NotificationsNotifier.new,
      retry: _noRetry,
    );
