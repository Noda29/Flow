import 'package:fl_chart/fl_chart.dart';
import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/progress/data/models/progress_models.dart';
import 'package:flow_mobile/features/progress/data/progress_api.dart';
import 'package:flow_mobile/features/progress/presentation/progress_screen.dart';
import 'package:flow_mobile/features/progress/presentation/widgets/progress_cards.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_progress_api.dart';

List<WeekTrend> _trendEndingWith(int? change) => [
  WeekTrend(
    weekStart: DateTime(2026, 12, 7),
    due: 4,
    onTime: 4,
    cumulativeOnTime: 6,
  ),
  WeekTrend(
    weekStart: DateTime(2026, 12, 14),
    due: 3,
    onTime: 1,
    cumulativeOnTime: 7,
    changeFromPrevious: change,
  ),
];

/// Audit cases: card errors, empty week, trend change sign.
void main() {
  late FakeProgressApi api;

  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);

  setUp(() => api = FakeProgressApi());

  /// Phone of 360×740 logical px: any overflow fails the test.
  Future<void> pumpScreen(WidgetTester tester) async {
    tester.view.devicePixelRatio = 2;
    tester.view.physicalSize = const Size(720, 1480);
    addTearDown(tester.view.reset);
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: ProviderContainer.test(
          overrides: [progressApiProvider.overrideWithValue(api)],
        ),
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          home: const ProgressScreen(),
        ),
      ),
    );
    await tester.pump();
    await tester.pump();
  }

  Future<void> scrollTo(WidgetTester tester, Finder finder) =>
      tester.scrollUntilVisible(
        finder,
        200,
        scrollable: find
            .descendant(
              of: find.byType(ListView),
              matching: find.byType(Scrollable),
            )
            .first,
      );

  Finder retryIn(Type card) =>
      find.descendant(of: find.byType(card), matching: find.text('Повторить'));

  group('WeekCard', () {
    testWidgets('should_show_error_and_no_counter_when_week_fails', (
      tester,
    ) async {
      api.weekResult = const ApiException(message: 'Неделя недоступна');
      await pumpScreen(tester);

      expect(find.text('Неделя недоступна'), findsOneWidget);
      expect(find.byKey(WeekCard.totalKey), findsNothing);
      expect(find.byType(BarChart), findsNothing);
      expect(retryIn(WeekCard), findsOneWidget);
    });

    testWidgets('should_show_empty_state_and_no_counter_when_days_are_empty', (
      tester,
    ) async {
      api.weekResult = WeekLoad(
        weekStart: DateTime(2026, 12, 14),
        total: 0,
        days: const [],
      );
      await pumpScreen(tester);

      expect(find.text('Нет данных за неделю'), findsOneWidget);
      expect(find.byKey(WeekCard.totalKey), findsNothing);
      expect(find.textContaining('дедлайнов:'), findsNothing);
    });

    testWidgets('should_show_empty_state_when_no_day_has_a_date', (
      tester,
    ) async {
      api.weekResult = const WeekLoad(
        weekStart: null,
        total: 2,
        days: [DayLoad(day: null, due: 2)],
      );
      await pumpScreen(tester);

      expect(find.text('Нет данных за неделю'), findsOneWidget);
      expect(find.byKey(WeekCard.totalKey), findsNothing);
    });

    testWidgets('should_show_counter_when_week_has_days', (tester) async {
      await pumpScreen(tester);

      expect(find.byKey(WeekCard.totalKey), findsOneWidget);
      expect(find.text('дедлайнов: 0'), findsOneWidget);
    });

    testWidgets('should_show_error_not_old_chart_when_refresh_fails', (
      tester,
    ) async {
      await pumpScreen(tester);
      expect(find.byType(BarChart), findsOneWidget);

      api.weekResult = const ApiException(message: 'Неделя недоступна');
      await tester.fling(find.byType(ListView), const Offset(0, 400), 1000);
      await tester.pumpAndSettle();

      expect(find.text('Неделя недоступна'), findsOneWidget);
      expect(find.byType(BarChart), findsNothing);
      expect(find.byKey(WeekCard.totalKey), findsNothing);
    });
  });

  testWidgets('should_show_error_with_retry_when_trend_fails', (tester) async {
    api.trendResult = const ApiException(message: 'Тренд недоступен');
    await pumpScreen(tester);
    await scrollTo(tester, find.text('Тренд недоступен'));

    expect(find.byType(LineChart), findsNothing);
    expect(retryIn(TrendCard), findsOneWidget);

    api.trendResult = _trendEndingWith(1);
    await tester.ensureVisible(retryIn(TrendCard));
    await tester.pump();
    await tester.tap(retryIn(TrendCard));
    await tester.pump();
    await tester.pump();
    expect(find.byType(LineChart), findsOneWidget);
  });

  testWidgets('should_show_error_with_retry_when_courses_fail', (tester) async {
    api.coursesResult = const ApiException(message: 'Предметы недоступны');
    await pumpScreen(tester);
    await scrollTo(tester, find.text('Предметы недоступны'));

    expect(retryIn(CoursesCard), findsOneWidget);
    final callsBefore = api.coursesCalls;

    api.coursesResult = const [
      CourseProgress(
        courseId: 1,
        subjectName: 'Базы данных',
        total: 2,
        done: 1,
      ),
    ];
    await tester.ensureVisible(retryIn(CoursesCard));
    await tester.pump();
    await tester.tap(retryIn(CoursesCard));
    await tester.pump();
    await tester.pump();

    expect(api.coursesCalls, callsBefore + 1);
    await scrollTo(tester, find.text('Базы данных'));
    expect(find.text('Предметы недоступны'), findsNothing);
  });

  group('trend change', () {
    testWidgets('should_show_red_minus_when_change_is_negative', (
      tester,
    ) async {
      api.trendResult = _trendEndingWith(-3);
      await pumpScreen(tester);
      await scrollTo(tester, find.byType(LineChart));

      expect(find.text('-3 к прошлой неделе'), findsOneWidget);
      expect(find.byIcon(Icons.trending_down), findsOneWidget);
      expect(find.byIcon(Icons.trending_up), findsNothing);
    });

    testWidgets('should_hide_change_badge_when_change_is_zero', (tester) async {
      api.trendResult = _trendEndingWith(0);
      await pumpScreen(tester);
      await scrollTo(tester, find.byType(LineChart));

      expect(find.textContaining('к прошлой неделе'), findsNothing);
      expect(find.text('Эта неделя: 1 из 3'), findsOneWidget);
    });

    testWidgets('should_hide_change_badge_when_change_is_unknown', (
      tester,
    ) async {
      api.trendResult = _trendEndingWith(null);
      await pumpScreen(tester);
      await scrollTo(tester, find.byType(LineChart));

      expect(find.textContaining('к прошлой неделе'), findsNothing);
      expect(find.text('Вовремя всего: 7'), findsOneWidget);
    });
  });
}
