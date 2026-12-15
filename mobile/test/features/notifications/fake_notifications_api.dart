import 'dart:async';

import 'package:flow_mobile/core/api/page_response.dart';
import 'package:flow_mobile/features/notifications/data/models/flow_notification.dart';
import 'package:flow_mobile/features/notifications/data/notifications_api.dart';

/// Test notification: long title (360 px ellipsis), fixed date.
FlowNotification fakeNotification(
  int id, {
  bool read = false,
  NotificationType? type,
}) => FlowNotification(
  id: id,
  type: type ?? NotificationType.newTask,
  title: 'Уведомление $id с довольно длинным заголовком для узкого экрана',
  body: 'Текст уведомления $id',
  createdAt: DateTime(2026, 12, 15, 9, 30),
  read: read,
);

/// NotificationsApi without HTTP: an in-memory server with [all] items.
///
/// * `*Error` — thrown by the call (after its gate, if any);
/// * `*Gate` — the call waits for the completer, to test in-flight states.
class FakeNotificationsApi implements NotificationsApi {
  FakeNotificationsApi(this.all);

  List<FlowNotification> all;

  Object? listError;
  Object? markError;
  Object? markAllError;
  Object? countError;

  /// Holds every list call.
  Completer<void>? listGate;

  /// Holds list calls of one page (any filter), e.g. `pageGates[1]`.
  final Map<int, Completer<void>> pageGates = {};
  Completer<void>? markGate;
  Completer<void>? markAllGate;

  final List<({bool unreadOnly, int page})> listCalls = [];
  final List<int> markReadCalls = [];
  int markAllCalls = 0;

  @override
  Future<PageResponse<FlowNotification>> list({
    bool unreadOnly = false,
    int page = 0,
    int size = NotificationsApi.pageSize,
  }) async {
    listCalls.add((unreadOnly: unreadOnly, page: page));
    if (listGate != null) await listGate!.future;
    if (pageGates[page] != null) await pageGates[page]!.future;
    if (listError != null) throw listError!;
    final source = [
      for (final n in all)
        if (!unreadOnly || !n.read) n,
    ];
    return PageResponse(
      items: source.skip(page * size).take(size).toList(),
      page: page,
      size: size,
      total: source.length,
    );
  }

  @override
  Future<int> unreadCount() async {
    if (countError != null) throw countError!;
    return all.where((n) => !n.read).length;
  }

  @override
  Future<FlowNotification> markRead(int id) async {
    markReadCalls.add(id);
    if (markGate != null) await markGate!.future;
    if (markError != null) throw markError!;
    final updated = all.firstWhere((n) => n.id == id).markedRead();
    all = [for (final n in all) n.id == id ? updated : n];
    return updated;
  }

  @override
  Future<int> markAllRead() async {
    markAllCalls++;
    if (markAllGate != null) await markAllGate!.future;
    if (markAllError != null) throw markAllError!;
    final marked = all.where((n) => !n.read).length;
    all = [for (final n in all) n.markedRead()];
    return marked;
  }
}
