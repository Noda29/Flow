import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/progress/data/models/gpa_models.dart';
import 'package:flow_mobile/features/progress/data/progress_api.dart';
import 'package:flow_mobile/features/progress/presentation/widgets/gpa_card.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_progress_api.dart';

Future<void> _pump(WidgetTester tester, FakeProgressApi api) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  await tester.pumpWidget(
    ProviderScope(
      overrides: [progressApiProvider.overrideWithValue(api)],
      child: MaterialApp(
        theme: AppTheme.light(useGoogleFonts: false),
        home: const Scaffold(body: SingleChildScrollView(child: GpaCard())),
      ),
    ),
  );
  await tester.pump();
  await tester.pump();
}

void main() {
  test('should_parse_gpa_when_backend_sends_courses', () {
    final g = GpaSummary.fromJson({
      'gpa': 3.5,
      'maxPoints': 4.0,
      'courses': [
        {
          'courseId': 1,
          'subjectName': 'Java',
          'finalPercent': 91.4,
          'points': 4,
        },
        {
          'courseId': 2,
          'subjectName': 'Физика',
          'finalPercent': null,
          'points': null,
        },
      ],
    });
    expect(g.gpa, 3.5);
    expect(g.courses.first.points, 4.0);
    expect(g.courses.last.isGraded, isFalse);
  });

  test('should_have_no_gpa_when_backend_sends_null', () {
    final g = GpaSummary.fromJson({
      'gpa': null,
      'maxPoints': 4.0,
      'courses': [],
    });
    expect(g.hasGpa, isFalse);
    expect(formatGpaPoints(g.gpa), '—');
  });

  test('should_format_points_with_comma_when_value_has_fraction', () {
    expect(formatGpaPoints(3), '3,0');
    expect(formatGpaPoints(3.33), '3,33');
  });

  testWidgets('should_show_gpa_and_courses_when_graded', (tester) async {
    final api = FakeProgressApi()
      ..gpaResult = const GpaSummary(
        gpa: 3.5,
        courses: [
          CourseGpa(
            courseId: 1,
            subjectName:
                'Объектно-ориентированное программирование на Java и Kotlin',
            finalPercent: 91.4,
            points: 4,
          ),
          CourseGpa(courseId: 2, subjectName: 'Физика'),
        ],
      );
    await _pump(tester, api);
    expect(find.byKey(GpaCard.valueKey), findsOneWidget);
    expect(find.textContaining('3,5'), findsOneWidget);
    expect(find.text('91% → 4,0'), findsOneWidget);
    expect(find.text('нет оценок'), findsOneWidget);
  });

  testWidgets('should_show_empty_state_when_gpa_is_null', (tester) async {
    await _pump(tester, FakeProgressApi());
    expect(find.text('Оценок пока нет'), findsOneWidget);
    expect(find.byKey(GpaCard.valueKey), findsNothing);
  });

  testWidgets('should_show_error_with_retry_when_request_fails', (
    tester,
  ) async {
    final api = FakeProgressApi()
      ..gpaResult = const ApiException(message: 'Сервер недоступен');
    await _pump(tester, api);
    expect(find.byType(ErrorView), findsOneWidget);
    expect(find.text('Повторить'), findsOneWidget);
  });
}
