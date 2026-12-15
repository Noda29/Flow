import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/notifications/application/notifications_providers.dart';
import 'package:flow_mobile/features/notifications/data/notifications_api.dart';
import 'package:flow_mobile/features/notifications/presentation/notifications_screen.dart';
import 'package:flow_mobile/features/notifications/presentation/widgets/notification_tile.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_notifications_api.dart';

/// Audit cases: stale data, races, double taps, «Непрочитанные», 360 px.
void main() {
  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);

  void usePhone(WidgetTester tester) {
    tester.view.devicePixelRatio = 2;
    tester.view.physicalSize = const Size(720, 1480);
    addTearDown(tester.view.reset);
  }

  ProviderContainer containerFor(FakeNotificationsApi api) =>
      ProviderContainer.test(
        overrides: [notificationsApiProvider.overrideWithValue(api)],
      );

  /// Phone of 360×740 logical px: any overflow fails the test.
  Future<void> pumpScreen(WidgetTester tester, FakeNotificationsApi api) async {
    usePhone(tester);
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: containerFor(api),
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          home: const NotificationsScreen(),
        ),
      ),
    );
    await tester.pump();
    await tester.pump();
  }

  Future<void> settle(WidgetTester tester) async {
    await tester.pump();
    await tester.pump();
  }

  Finder tile(int id) => find.byKey(ValueKey('notification.$id'));

  group('states', () {
    testWidgets('should_show_error_not_old_items_when_filter_switch_fails', (
      tester,
    ) async {
      final api = FakeNotificationsApi([fakeNotification(1)]);
      await pumpScreen(tester, api);
      expect(tile(1), findsOneWidget);

      api.listError = const ApiException(message: 'Сервер не отвечает');
      await tester.tap(find.byKey(NotificationsScreen.unreadFilter));
      await settle(tester);

      expect(find.text('Сервер не отвечает'), findsOneWidget);
      expect(find.byType(NotificationTile), findsNothing);
    });

    testWidgets('should_show_skeleton_not_old_items_while_other_filter_loads', (
      tester,
    ) async {
      final api = FakeNotificationsApi([
        fakeNotification(1),
        fakeNotification(2, read: true),
      ]);
      await pumpScreen(tester, api);
      expect(find.byType(NotificationTile), findsNWidgets(2));

      api.listGate = Completer<void>();
      await tester.tap(find.byKey(NotificationsScreen.unreadFilter));
      await tester.pump();

      expect(find.byType(Skeleton), findsWidgets);
      expect(find.byType(NotificationTile), findsNothing);

      api.listGate!.complete();
      await settle(tester);
      expect(find.byType(NotificationTile), findsOneWidget);
    });

    testWidgets('should_show_progress_bar_with_items_while_refreshing', (
      tester,
    ) async {
      final api = FakeNotificationsApi([fakeNotification(1)]);
      final container = containerFor(api);
      usePhone(tester);
      await tester.pumpWidget(
        UncontrolledProviderScope(
          container: container,
          child: MaterialApp(
            theme: AppTheme.light(useGoogleFonts: false),
            home: const NotificationsScreen(),
          ),
        ),
      );
      await settle(tester);

      api.listGate = Completer<void>();
      container.invalidate(notificationsProvider);
      await tester.pump();

      expect(find.byKey(NotificationsScreen.refreshingBar), findsOneWidget);
      expect(tile(1), findsOneWidget);

      api.listGate!.complete();
      await settle(tester);
      expect(find.byKey(NotificationsScreen.refreshingBar), findsNothing);
    });

    testWidgets('should_show_error_not_old_items_when_refresh_fails', (
      tester,
    ) async {
      final api = FakeNotificationsApi([fakeNotification(1, read: true)]);
      await pumpScreen(tester, api);

      api.listError = const ApiException(message: 'Нет соединения');
      await tester.fling(tile(1), const Offset(0, 400), 1000);
      await tester.pumpAndSettle();

      expect(find.text('Нет соединения'), findsOneWidget);
      expect(find.byType(NotificationTile), findsNothing);
    });

    testWidgets('should_keep_items_and_show_message_when_load_more_fails', (
      tester,
    ) async {
      final api = FakeNotificationsApi([
        for (var i = 1; i <= 25; i++) fakeNotification(i, read: true),
      ]);
      await pumpScreen(tester, api);
      api.listError = const ApiException(message: 'Сервер не отвечает');

      final more = find.byKey(NotificationsScreen.loadMoreButton);
      await tester.scrollUntilVisible(more, 300);
      await tester.ensureVisible(more);
      await tester.pump();
      await tester.tap(more);
      await settle(tester);

      expect(find.text('Сервер не отвечает'), findsOneWidget);
      expect(find.byType(NotificationTile), findsWidgets);
      expect(find.text('Повторить'), findsOneWidget);

      api.listError = null;
      await tester.tap(more);
      await settle(tester);
      await tester.scrollUntilVisible(tile(25), 300);
      expect(find.text('Сервер не отвечает'), findsNothing);
      expect(more, findsNothing);
    });

    testWidgets('should_show_read_all_when_unread_count_fails', (tester) async {
      final api = FakeNotificationsApi([fakeNotification(1)])
        ..countError = const ApiException(message: 'Счётчик недоступен');
      await pumpScreen(tester, api);

      expect(find.byKey(NotificationsScreen.readAllButton), findsOneWidget);
      expect(find.text('Непрочитанные'), findsOneWidget);

      await tester.tap(find.byKey(NotificationsScreen.readAllButton));
      await settle(tester);
      expect(api.markAllCalls, 1);
      expect(find.byKey(NotificationTile.markReadKey(1)), findsNothing);
    });
  });

  group('races and double taps', () {
    testWidgets('should_drop_next_page_when_filter_changes_during_load_more', (
      tester,
    ) async {
      final api = FakeNotificationsApi([
        fakeNotification(1),
        fakeNotification(2),
        for (var i = 3; i <= 25; i++) fakeNotification(i, read: true),
      ]);
      await pumpScreen(tester, api);
      api.pageGates[1] = Completer<void>();

      final more = find.byKey(NotificationsScreen.loadMoreButton);
      await tester.scrollUntilVisible(more, 300);
      await tester.ensureVisible(more);
      await tester.pump();
      await tester.tap(more);
      await tester.pump();
      expect(api.listCalls.last, (unreadOnly: false, page: 1));

      await tester.scrollUntilVisible(
        find.byKey(NotificationsScreen.unreadFilter),
        -300,
      );
      await tester.tap(find.byKey(NotificationsScreen.unreadFilter));
      await settle(tester);
      expect(find.byType(NotificationTile), findsNWidgets(2));

      api.pageGates[1]!.complete();
      await settle(tester);

      // Page 1 of «Все» must not be appended to «Непрочитанные».
      expect(find.byType(NotificationTile), findsNWidgets(2));
      expect(tile(21), findsNothing);
      expect(tester.takeException(), isNull);
    });

    testWidgets('should_mark_read_once_when_tile_is_tapped_twice', (
      tester,
    ) async {
      final api = FakeNotificationsApi([fakeNotification(1)])
        ..markGate = Completer<void>();
      await pumpScreen(tester, api);

      await tester.tap(find.byKey(NotificationTile.markReadKey(1)));
      await tester.pump();
      expect(find.byKey(NotificationTile.markingKey(1)), findsOneWidget);
      await tester.tap(tile(1));
      await tester.pump();

      api.markGate!.complete();
      await settle(tester);

      expect(api.markReadCalls, [1]);
      expect(find.byKey(NotificationTile.markingKey(1)), findsNothing);
      expect(find.byKey(NotificationTile.markReadKey(1)), findsNothing);
    });

    testWidgets('should_mark_all_once_when_read_all_is_tapped_twice', (
      tester,
    ) async {
      final api = FakeNotificationsApi([
        fakeNotification(1),
        fakeNotification(2),
      ])..markAllGate = Completer<void>();
      await pumpScreen(tester, api);

      final readAll = find.byKey(NotificationsScreen.readAllButton);
      await tester.tap(readAll);
      await tester.pump();
      await tester.tap(readAll, warnIfMissed: false);
      await tester.pump();
      // While «Прочитать все» runs, single taps are blocked too.
      expect(find.byKey(NotificationTile.markReadKey(1)), findsNothing);

      api.markAllGate!.complete();
      await settle(tester);

      expect(api.markAllCalls, 1);
      expect(api.markReadCalls, isEmpty);
      expect(readAll, findsNothing);
    });

    testWidgets('should_show_snackbar_and_keep_unread_when_mark_all_fails', (
      tester,
    ) async {
      final api = FakeNotificationsApi([fakeNotification(1)])
        ..markAllError = const ApiException(message: 'Недостаточно прав');
      await pumpScreen(tester, api);

      await tester.tap(find.byKey(NotificationsScreen.readAllButton));
      await settle(tester);

      expect(find.text('Недостаточно прав'), findsOneWidget);
      expect(find.byKey(NotificationTile.markReadKey(1)), findsOneWidget);
      expect(find.byKey(NotificationsScreen.readAllButton), findsOneWidget);
    });

    test('should_not_write_into_new_filter_when_mark_read_ends_late', () async {
      final api = FakeNotificationsApi([
        fakeNotification(1),
        fakeNotification(2),
      ])..markGate = Completer<void>();
      final container = containerFor(api);
      container.listen(notificationsProvider, (_, _) {});
      await container.read(notificationsProvider.future);

      final marking = container
          .read(notificationsProvider.notifier)
          .markRead(1);
      container.read(unreadOnlyProvider.notifier).set(true);
      final unread = await container.read(notificationsProvider.future);
      api.markGate!.complete();
      await marking;

      final feed = container.read(notificationsProvider).requireValue;
      expect(unread.unreadOnly, isTrue);
      expect(feed.unreadOnly, isTrue);
      expect(feed.markingIds, isEmpty);
      expect(feed.items.map((n) => n.id), [1, 2]);
    });
  });

  group('«Непрочитанные»', () {
    testWidgets('should_remove_item_and_update_counter_when_marked_read', (
      tester,
    ) async {
      final api = FakeNotificationsApi([
        fakeNotification(1),
        fakeNotification(2),
        fakeNotification(3),
      ]);
      await pumpScreen(tester, api);
      await tester.tap(find.byKey(NotificationsScreen.unreadFilter));
      await settle(tester);
      expect(find.text('Непрочитанные · 3'), findsOneWidget);

      await tester.tap(find.byKey(NotificationTile.markReadKey(1)));
      await settle(tester);

      expect(tile(1), findsNothing);
      expect(find.byType(NotificationTile), findsNWidgets(2));
      expect(find.text('Непрочитанные · 2'), findsOneWidget);
    });

    testWidgets('should_load_the_rest_when_items_were_read_before_load_more', (
      tester,
    ) async {
      final api = FakeNotificationsApi([
        for (var i = 1; i <= 22; i++) fakeNotification(i),
      ]);
      await pumpScreen(tester, api);
      await tester.tap(find.byKey(NotificationsScreen.unreadFilter));
      await settle(tester);

      await tester.tap(find.byKey(NotificationTile.markReadKey(1)));
      await settle(tester);
      await tester.tap(find.byKey(NotificationTile.markReadKey(2)));
      await settle(tester);

      final more = find.byKey(NotificationsScreen.loadMoreButton);
      await tester.scrollUntilVisible(more, 300);
      await tester.ensureVisible(more);
      await tester.pump();
      await tester.tap(more);
      await settle(tester);

      // 18 left of the first page + the 2 that were on page 1 before.
      await tester.scrollUntilVisible(tile(22), 300);
      expect(tile(21), findsOneWidget);
      expect(more, findsNothing);
    });
  });

  testWidgets('should_fit_title_and_read_all_next_to_back_button_at_360', (
    tester,
  ) async {
    usePhone(tester);
    final api = FakeNotificationsApi([fakeNotification(1)]);
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: containerFor(api),
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          initialRoute: '/notifications',
          routes: {
            '/': (_) => const SizedBox.shrink(),
            '/notifications': (_) => const NotificationsScreen(),
          },
        ),
      ),
    );
    await settle(tester);

    expect(find.byType(BackButton), findsOneWidget);
    expect(find.byKey(NotificationsScreen.readAllButton), findsOneWidget);
    final title = tester.renderObject<RenderParagraph>(
      find.descendant(
        of: find.byType(AppBar),
        matching: find.text('Уведомления'),
      ),
    );
    // Laid out at full width: not cut with an ellipsis.
    expect(
      title.size.width,
      greaterThanOrEqualTo(title.getMaxIntrinsicWidth(double.infinity) - 0.5),
    );
  });
}
