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

/// The loaded part of the list for one filter, plus what is in flight.
class NotificationsFeed {
  const NotificationsFeed({
    required this.unreadOnly,
    required this.items,
    required this.size,
    required this.total,
    this.loadingMore = false,
    this.loadMoreError,
    this.markingIds = const {},
    this.markingAll = false,
  });

  /// The filter these items were loaded with. The screen shows the items only
  /// while it matches the selected filter (no data of the other filter).
  final bool unreadOnly;

  final List<FlowNotification> items;
  final int size;

  /// Items on the server for [unreadOnly]; kept in sync with local removals.
  final int total;
  final bool loadingMore;

  /// Error of the last «Показать ещё»; the loaded items stay on screen.
  final String? loadMoreError;

  /// Notifications whose «прочитано» request is in flight.
  final Set<int> markingIds;

  /// «Прочитать все» is in flight.
  final bool markingAll;

  bool get hasNext => items.length < total;

  bool get hasUnread => items.any((n) => !n.read);

  bool isMarking(int id) => markingAll || markingIds.contains(id);

  /// Page that holds the first item not loaded yet. Counting by offset (not
  /// «last page + 1») keeps paging right after items left the «Непрочитанные»
  /// list; overlapping items are dropped by id.
  int get nextPage => size <= 0 ? 0 : items.length ~/ size;

  NotificationsFeed copyWith({
    List<FlowNotification>? items,
    int? total,
    bool? loadingMore,
    String? loadMoreError,
    bool clearLoadMoreError = false,
    Set<int>? markingIds,
    bool? markingAll,
  }) => NotificationsFeed(
    unreadOnly: unreadOnly,
    items: items ?? this.items,
    size: size,
    total: total ?? this.total,
    loadingMore: loadingMore ?? this.loadingMore,
    loadMoreError: clearLoadMoreError
        ? null
        : (loadMoreError ?? this.loadMoreError),
    markingIds: markingIds ?? this.markingIds,
    markingAll: markingAll ?? this.markingAll,
  );
}

/// Paginated list for the current filter; reloads from page 0 when the
/// filter changes or on refresh. Mutations throw [ApiException] for the
/// screen to show.
///
/// Riverpod 3 creates a new notifier on every rebuild (filter change,
/// invalidate) and `ref.mounted` of the old one turns false, so an answer
/// that arrives after a rebuild is dropped by [_isCurrent] instead of being
/// mixed into the list of another filter.
class NotificationsNotifier extends AsyncNotifier<NotificationsFeed> {
  NotificationsApi get _api => ref.read(notificationsApiProvider);

  NotificationsFeed? get _current => state.hasValue ? state.requireValue : null;

  /// The list mutations may act on: loaded, not reloading, not failed, and
  /// of the selected filter. While a rebuild is pending the previous value
  /// is still in [state]; writing AsyncData over it would hide the loading.
  NotificationsFeed? get _ready {
    final feed = _current;
    if (feed == null || state.isLoading || state.hasError) return null;
    return feed.unreadOnly == ref.read(unreadOnlyProvider) ? feed : null;
  }

  /// True while this notifier still owns the list for [unreadOnly].
  bool _isCurrent(bool unreadOnly) =>
      ref.mounted &&
      ref.read(unreadOnlyProvider) == unreadOnly &&
      _current?.unreadOnly == unreadOnly;

  @override
  Future<NotificationsFeed> build() async {
    final unreadOnly = ref.watch(unreadOnlyProvider);
    final first = await ref
        .watch(notificationsApiProvider)
        .list(unreadOnly: unreadOnly);
    return NotificationsFeed(
      unreadOnly: unreadOnly,
      items: first.items,
      size: first.size > 0 ? first.size : NotificationsApi.pageSize,
      total: first.total,
    );
  }

  /// Loads the next page («Показать ещё»).
  Future<void> loadMore() async {
    final current = _ready;
    if (current == null || !current.hasNext || current.loadingMore) return;
    final filter = current.unreadOnly;
    state = AsyncData(
      current.copyWith(loadingMore: true, clearLoadMoreError: true),
    );
    try {
      final next = await _api.list(
        unreadOnly: filter,
        page: current.nextPage,
        size: current.size,
      );
      if (!_isCurrent(filter)) return;
      final latest = _current!;
      final known = {for (final n in latest.items) n.id};
      state = AsyncData(
        latest.copyWith(
          items: [
            ...latest.items,
            ...next.items.where((n) => !known.contains(n.id)),
          ],
          total: next.total,
          loadingMore: false,
        ),
      );
    } catch (error) {
      if (!_isCurrent(filter)) return;
      state = AsyncData(
        _current!.copyWith(
          loadingMore: false,
          loadMoreError: ApiException.messageOf(
            error,
            fallback: 'Не удалось загрузить ещё',
          ),
        ),
      );
    }
  }

  /// Marks one notification read. In «Непрочитанные» it leaves the list
  /// (and the total), so the list keeps matching the filter.
  /// A second call for the same id while the first is in flight is ignored.
  Future<void> markRead(int id) async {
    final current = _ready;
    if (current == null || current.isMarking(id)) return;
    final filter = current.unreadOnly;
    state = AsyncData(
      current.copyWith(markingIds: {...current.markingIds, id}),
    );
    try {
      final updated = await _api.markRead(id);
      if (!_isCurrent(filter)) return;
      final latest = _current!;
      final contains = latest.items.any((n) => n.id == id);
      state = AsyncData(
        latest.copyWith(
          items: filter
              ? [
                  for (final n in latest.items)
                    if (n.id != id) n,
                ]
              : [for (final n in latest.items) n.id == id ? updated : n],
          total: filter && contains ? latest.total - 1 : latest.total,
          markingIds: {...latest.markingIds}..remove(id),
        ),
      );
    } catch (_) {
      if (_isCurrent(filter)) {
        final latest = _current!;
        state = AsyncData(
          latest.copyWith(markingIds: {...latest.markingIds}..remove(id)),
        );
      }
      rethrow;
    }
  }

  /// «Прочитать все». In «Непрочитанные» nothing is left to show.
  /// A second call while the first is in flight is ignored.
  Future<void> markAllRead() async {
    final current = _ready;
    if (current == null || current.markingAll) return;
    final filter = current.unreadOnly;
    state = AsyncData(current.copyWith(markingAll: true));
    try {
      await _api.markAllRead();
      if (!_isCurrent(filter)) return;
      final latest = _current!;
      state = AsyncData(
        filter
            ? latest.copyWith(items: const [], total: 0, markingAll: false)
            : latest.copyWith(
                items: [for (final n in latest.items) n.markedRead()],
                markingAll: false,
              ),
      );
    } catch (_) {
      if (_isCurrent(filter)) {
        state = AsyncData(_current!.copyWith(markingAll: false));
      }
      rethrow;
    }
  }
}

final notificationsProvider =
    AsyncNotifierProvider.autoDispose<NotificationsNotifier, NotificationsFeed>(
      NotificationsNotifier.new,
      retry: _noRetry,
    );
