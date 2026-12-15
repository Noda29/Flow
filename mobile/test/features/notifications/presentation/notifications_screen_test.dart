import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/api/page_response.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/notifications/data/models/flow_notification.dart';
import 'package:flow_mobile/features/notifications/data/notifications_api.dart';
import 'package:flow_mobile/features/notifications/presentation/notifications_screen.dart';
import 'package:flow_mobile/features/notifications/presentation/widgets/notification_tile.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

FlowNotification _n(int id, {bool read = false, NotificationType? type}) =>
    FlowNotification(
      id: id,
      type: type ?? NotificationType.newTask,
      title: 'Уведомление $id с довольно длинным заголовком для узкого экрана',
      body: 'Текст уведомления $id',
      createdAt: DateTime(2026, 12, 15, 9, 30),
      read: read,
    );

/// NotificationsApi without HTTP: an in-memory server with [all] items.
class FakeNotificationsApi implements NotificationsApi {
  FakeNotificationsApi(this.all);

  List<FlowNotification> all;
  Object? listError;
  Object? markError;
  Completer<void>? listGate;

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
  Future<int> unreadCount() async => all.where((n) => !n.read).length;

  @override
  Future<FlowNotification> markRead(int id) async {
    markReadCalls.add(id);
    if (markError != null) throw markError!;
    final updated = all.firstWhere((n) => n.id == id).markedRead();
    all = [for (final n in all) n.id == id ? updated : n];
    return updated;
  }

  @override
  Future<int> markAllRead() async {
    markAllCalls++;
    final marked = all.where((n) => !n.read).length;
    all = [for (final n in all) n.markedRead()];
    return marked;
  }
}

void main() {
  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);

  /// Phone of 360×740 logical px: any overflow fails the test.
  Future<void> pumpScreen(WidgetTester tester, FakeNotificationsApi api) async {
    tester.view.devicePixelRatio = 2;
    tester.view.physicalSize = const Size(720, 1480);
    addTearDown(tester.view.reset);
    final container = ProviderContainer.test(
      overrides: [notificationsApiProvider.overrideWithValue(api)],
    );
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          home: const NotificationsScreen(),
        ),
      ),
    );
    await tester.pump();
    await tester.pump();
  }

  testWidgets('should_show_skeleton_when_list_is_loading', (tester) async {
    final api = FakeNotificationsApi([_n(1)])..listGate = Completer<void>();

    await pumpScreen(tester, api);

    expect(find.byType(Skeleton), findsWidgets);
    expect(find.byType(NotificationTile), findsNothing);
  });

  testWidgets('should_show_empty_state_when_there_are_no_notifications', (
    tester,
  ) async {
    await pumpScreen(tester, FakeNotificationsApi([]));

    expect(find.text('Уведомлений нет'), findsOneWidget);
    expect(find.byKey(NotificationsScreen.readAllButton), findsNothing);
  });

  testWidgets('should_show_error_and_retry_when_list_fails_to_load', (
    tester,
  ) async {
    final api = FakeNotificationsApi([_n(1)])
      ..listError = const ApiException(message: 'Сервер не отвечает');
    await pumpScreen(tester, api);

    expect(find.text('Сервер не отвечает'), findsOneWidget);

    api.listError = null;
    await tester.tap(find.text('Повторить'));
    await tester.pump();
    await tester.pump();

    expect(find.byType(NotificationTile), findsOneWidget);
  });

  testWidgets('should_highlight_unread_and_high_risk_when_list_is_loaded', (
    tester,
  ) async {
    final api = FakeNotificationsApi([
      _n(1, type: NotificationType.highRisk),
      _n(2, read: true, type: NotificationType.workAccepted),
    ]);
    await pumpScreen(tester, api);

    expect(find.byType(NotificationTile), findsNWidgets(2));
    expect(find.text('Риск сорвать срок'), findsOneWidget);
    expect(find.text('Работа принята'), findsOneWidget);
    expect(find.byKey(NotificationTile.markReadKey(1)), findsOneWidget);
    expect(find.byKey(NotificationTile.markReadKey(2)), findsNothing);
    expect(find.text('Непрочитанные · 1'), findsOneWidget);
    expect(find.textContaining('15 дек'), findsNWidgets(2));
  });

  testWidgets('should_mark_one_read_when_read_button_is_tapped', (
    tester,
  ) async {
    final api = FakeNotificationsApi([_n(1), _n(2)]);
    await pumpScreen(tester, api);
    expect(find.text('Непрочитанные · 2'), findsOneWidget);

    await tester.tap(find.byKey(NotificationTile.markReadKey(1)));
    await tester.pump();
    await tester.pump();

    expect(api.markReadCalls, [1]);
    expect(find.byKey(NotificationTile.markReadKey(1)), findsNothing);
    expect(find.byKey(NotificationTile.markReadKey(2)), findsOneWidget);
    expect(find.text('Непрочитанные · 1'), findsOneWidget);
  });

  testWidgets('should_show_snackbar_when_mark_read_fails', (tester) async {
    final api = FakeNotificationsApi([_n(1)])
      ..markError = const ApiException(message: 'Не найдено');
    await pumpScreen(tester, api);

    await tester.tap(find.byKey(NotificationTile.markReadKey(1)));
    await tester.pump();
    await tester.pump();

    expect(find.text('Не найдено'), findsOneWidget);
    expect(find.byKey(NotificationTile.markReadKey(1)), findsOneWidget);
  });

  testWidgets('should_mark_all_read_when_read_all_is_tapped', (tester) async {
    final api = FakeNotificationsApi([_n(1), _n(2), _n(3, read: true)]);
    await pumpScreen(tester, api);

    await tester.tap(find.byKey(NotificationsScreen.readAllButton));
    await tester.pump();
    await tester.pump();

    expect(api.markAllCalls, 1);
    expect(find.byIcon(Icons.done), findsNothing);
    expect(find.byKey(NotificationsScreen.readAllButton), findsNothing);
    expect(find.text('Непрочитанные'), findsOneWidget);
  });

  testWidgets('should_request_unread_only_when_filter_is_switched', (
    tester,
  ) async {
    final api = FakeNotificationsApi([_n(1), _n(2, read: true)]);
    await pumpScreen(tester, api);
    expect(find.byType(NotificationTile), findsNWidgets(2));

    await tester.tap(find.byKey(NotificationsScreen.unreadFilter));
    await tester.pump();
    await tester.pump();

    expect(api.listCalls.last, (unreadOnly: true, page: 0));
    expect(find.byType(NotificationTile), findsOneWidget);

    await tester.tap(find.byKey(NotificationsScreen.readAllButton));
    await tester.pump();
    await tester.pump();
    expect(find.text('Непрочитанных нет'), findsOneWidget);
  });

  testWidgets('should_load_next_page_when_show_more_is_tapped', (tester) async {
    final api = FakeNotificationsApi([
      for (var i = 1; i <= 25; i++) _n(i, read: true),
    ]);
    await pumpScreen(tester, api);

    final more = find.byKey(NotificationsScreen.loadMoreButton);
    await tester.scrollUntilVisible(more, 300);
    // scrollUntilVisible stops when the button only peeks in at the bottom.
    await tester.ensureVisible(more);
    await tester.pump();
    await tester.tap(more);
    await tester.pump();
    await tester.pump();

    expect(api.listCalls.last, (unreadOnly: false, page: 1));
    await tester.scrollUntilVisible(
      find.byKey(const ValueKey('notification.25')),
      300,
    );
    expect(find.byKey(NotificationsScreen.loadMoreButton), findsNothing);
  });

  testWidgets('should_reload_list_when_pulled_to_refresh', (tester) async {
    final api = FakeNotificationsApi([_n(1, read: true)]);
    await pumpScreen(tester, api);
    expect(api.listCalls, hasLength(1));

    await tester.fling(
      find.byType(NotificationTile),
      const Offset(0, 400),
      1000,
    );
    await tester.pumpAndSettle();

    expect(api.listCalls, hasLength(2));
  });
}
