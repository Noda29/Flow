import 'dart:async';

import 'package:fl_chart/fl_chart.dart';
import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/progress/data/models/progress_models.dart';
import 'package:flow_mobile/features/progress/data/progress_api.dart';
import 'package:flow_mobile/features/progress/presentation/progress_screen.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

/// ProgressApi without HTTP. Each `*Result` is a value, an error to throw,
/// or a [Completer] whose future is returned (to keep the card loading).
class FakeProgressApi implements ProgressApi {
  Object monthResult = const MonthProgress(
    month: '2026-12',
    done: 0,
    total: 0,
    percent: 0,
  );
  Object weekResult = WeekLoad(
    weekStart: DateTime(2026, 12, 14),
    total: 0,
    days: [
      for (var i = 0; i < 7; i++)
        DayLoad(day: DateTime(2026, 12, 14 + i), due: 0),
    ],
  );
  Object trendResult = const <WeekTrend>[];
  Object coursesResult = const <CourseProgress>[];

  int monthCalls = 0;
  int coursesCalls = 0;

  Future<T> _answer<T>(Object result) {
    if (result is Completer<T>) return result.future;
    if (result is T) return Future<T>.value(result as T);
    return Future<T>.error(result);
  }

  @override
  Future<MonthProgress> month() {
    monthCalls++;
    return _answer(monthResult);
  }

  @override
  Future<WeekLoad> week() => _answer(weekResult);

  @override
  Future<List<WeekTrend>> trend({int weeks = ProgressApi.trendWeeks}) =>
      _answer(trendResult);

  @override
  Future<List<CourseProgress>> courses() {
    coursesCalls++;
    return _answer(coursesResult);
  }
}

final _week = WeekLoad(
  weekStart: DateTime(2026, 12, 14),
  total: 5,
  days: [
    for (var i = 0; i < 7; i++)
      DayLoad(day: DateTime(2026, 12, 14 + i), due: i == 2 ? 3 : i % 2),
  ],
);

final _trend = [
  for (var i = 0; i < 8; i++)
    WeekTrend(
      weekStart: DateTime(2026, 10, 26).add(Duration(days: 7 * i)),
      due: 3 + i % 2,
      onTime: 2 + i % 3,
      cumulativeOnTime: 10 + i,
      changeFromPrevious: i == 0 ? null : 2,
    ),
];

const _courses = [
  CourseProgress(
    courseId: 1,
    subjectName: 'Объектно-ориентированное программирование на Java и Kotlin',
    total: 5,
    done: 17,
    myScorePercent: 91.4,
    groupScorePercent: 78,
  ),
  CourseProgress(
    courseId: 2,
    subjectName: 'Английский язык',
    total: 0,
    done: 0,
  ),
];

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
    final container = ProviderContainer.test(
      overrides: [progressApiProvider.overrideWithValue(api)],
    );
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          home: const ProgressScreen(),
        ),
      ),
    );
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

  testWidgets('should_show_skeletons_when_data_is_loading', (tester) async {
    api
      ..monthResult = Completer<MonthProgress>()
      ..weekResult = Completer<WeekLoad>()
      ..trendResult = Completer<List<WeekTrend>>()
      ..coursesResult = Completer<List<CourseProgress>>();

    await pumpScreen(tester);

    expect(find.text('Мой прогресс'), findsOneWidget);
    expect(find.byType(Skeleton), findsWidgets);
    expect(find.byType(PieChart), findsNothing);
  });

  testWidgets('should_show_error_and_retry_when_month_fails_to_load', (
    tester,
  ) async {
    api.monthResult = const ApiException(message: 'Сервер не отвечает');
    await pumpScreen(tester);

    expect(find.text('Сервер не отвечает'), findsOneWidget);

    api.monthResult = const MonthProgress(
      month: '2026-12',
      done: 3,
      total: 4,
      percent: 75,
    );
    await tester.tap(find.text('Повторить'));
    await tester.pump();
    await tester.pump();

    expect(api.monthCalls, 2);
    expect(find.text('75%'), findsOneWidget);
    expect(find.text('3 из 4'), findsOneWidget);
  });

  testWidgets('should_render_charts_without_crash_when_all_series_are_zero', (
    tester,
  ) async {
    await pumpScreen(tester);

    expect(find.byType(PieChart), findsOneWidget);
    expect(find.text('0%'), findsOneWidget);
    expect(find.text('Задач с дедлайном в этом месяце нет'), findsOneWidget);
    expect(find.byType(BarChart), findsOneWidget);
    expect(find.text('На этой неделе дедлайнов нет'), findsOneWidget);

    await scrollTo(tester, find.text('Пока нет данных за прошлые недели'));
    await scrollTo(tester, find.text('Предметов пока нет'));
    expect(find.text('Предметов пока нет'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('should_show_charts_and_courses_when_data_is_loaded', (
    tester,
  ) async {
    api
      ..monthResult = const MonthProgress(
        month: '2026-12',
        done: 17,
        total: 5,
        percent: 340,
      )
      ..weekResult = _week
      ..trendResult = _trend
      ..coursesResult = _courses;
    await pumpScreen(tester);

    // «17 из 5» from the mock-up is never shown.
    expect(find.text('5 из 5'), findsOneWidget);
    expect(find.text('100%'), findsOneWidget);
    expect(find.text('задач выполнено за декабрь'), findsOneWidget);
    expect(find.text('дедлайнов: 5'), findsOneWidget);
    expect(find.byType(BarChart), findsOneWidget);

    await scrollTo(tester, find.byType(LineChart));
    expect(find.text('+2 к прошлой неделе'), findsOneWidget);
    expect(find.text('Вовремя всего: 17'), findsOneWidget);

    await scrollTo(tester, find.text('Английский язык'));
    expect(find.text('задач 5 из 5'), findsOneWidget);
    expect(find.text('91%'), findsOneWidget);
    expect(find.text('78%'), findsOneWidget);
    expect(find.text('—'), findsNWidgets(2));
  });

  testWidgets('should_draw_single_week_trend_when_only_one_week_exists', (
    tester,
  ) async {
    api.trendResult = [
      WeekTrend(
        weekStart: DateTime(2026, 12, 14),
        due: 0,
        onTime: 0,
        cumulativeOnTime: 0,
      ),
    ];
    await pumpScreen(tester);

    await scrollTo(tester, find.byType(LineChart));
    expect(find.byType(LineChart), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('should_reload_data_when_pulled_to_refresh', (tester) async {
    await pumpScreen(tester);
    expect(api.monthCalls, 1);

    await tester.fling(find.byType(ListView), const Offset(0, 400), 1000);
    await tester.pumpAndSettle();

    expect(api.monthCalls, 2);
    expect(api.coursesCalls, 2);
  });
}
