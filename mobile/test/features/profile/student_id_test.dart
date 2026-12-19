import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/profile/data/models/student_id.dart';
import 'package:flow_mobile/features/profile/presentation/widgets/student_id_card.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

void main() {
  test('should_pad_user_id_to_five_digits_when_number_is_built', () {
    expect(StudentId.number(12), 'FLOW-00012');
    expect(StudentId.number(123456), 'FLOW-123456');
    expect(StudentId.number(-3), 'FLOW-00000');
  });

  test('should_start_new_academic_year_in_september_when_year_is_built', () {
    expect(StudentId.academicYear(DateTime(2026, 8, 31)), '2025/2026');
    expect(StudentId.academicYear(DateTime(2026, 9, 1)), '2026/2027');
    expect(StudentId.academicYear(DateTime(2027, 1, 15)), '2026/2027');
  });

  test('should_draw_three_corner_squares_when_pattern_is_built', () {
    final rows = StudentId.rows(StudentId.pattern('FLOW-00012'));

    expect(rows, hasLength(StudentId.codeSize));
    expect(rows.every((r) => r.length == StudentId.codeSize), isTrue);
    expect(rows[0], startsWith('#######.'));
    expect(rows[0], endsWith('.#######'));
    expect(rows[3], startsWith('#.###.#.'));
    expect(rows[20], startsWith('#######.'));
  });

  // Golden values from frontend/src/lib/student-id.test.ts: the web card and
  // the phone card show the same picture for one student.
  test('should_match_web_golden_when_seed_is_flow_00012', () {
    expect(StudentId.fnv1a('FLOW-00012'), 648394091);
    final rows = StudentId.rows(StudentId.pattern('FLOW-00012'));
    expect(rows[8], '##....##.#..###..#..#');
    expect(rows[14], '#######.####.###.#...');
  });

  testWidgets('should_show_card_without_overflow_when_phone_is_360_wide', (
    tester,
  ) async {
    tester.view.devicePixelRatio = 2;
    tester.view.physicalSize = const Size(720, 1480);
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      MaterialApp(
        theme: AppTheme.light(useGoogleFonts: false),
        home: Scaffold(
          body: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              StudentIdCard(
                userId: 12,
                fullName: 'Кенешбекова Бегайым Кенешбековна',
                groupCode: 'D-23-2',
                today: DateTime(2026, 12, 19),
              ),
            ],
          ),
        ),
      ),
    );

    expect(find.text('FLOW-00012'), findsOneWidget);
    expect(find.text('D-23-2'), findsOneWidget);
    expect(find.text('2026/2027'), findsOneWidget);
    expect(find.byType(StudentIdCode), findsOneWidget);
    expect(find.textContaining('ИИН'), findsNothing);
    expect(tester.takeException(), isNull);
  });
}
