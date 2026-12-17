import 'package:flow_mobile/features/learning/data/learning_api.dart';
import 'package:flow_mobile/features/learning/data/models/learning_models.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('should_sort_lessons_by_start_when_schedule_is_parsed', () {
    final s = Schedule.fromJson({
      'from': '2026-12-14',
      'to': '2026-12-20',
      'lessons': [
        {
          'id': 2,
          'type': 'PRACTICE',
          'subjectName': 'ООП',
          'startsAt': '2026-12-17T08:00:00Z',
          'endsAt': '2026-12-17T09:30:00Z',
          'roomCode': '209',
        },
        {
          'id': 1,
          'type': 'LECTURE',
          'subjectName': 'Базы данных',
          'startsAt': '2026-12-17T04:00:00Z',
          'teacherName': 'Айдар Асакеев',
        },
      ],
    });

    expect(s.lessons.map((l) => l.id), [1, 2]);
    expect(s.lessons.first.teacherName, 'Айдар Асакеев');
    expect(s.lessons.last.roomCode, '209');
    expect(s.lessons.first.startsAt!.isUtc, isFalse);
  });

  test('should_read_student_and_clamp_percent_when_grade_is_parsed', () {
    final g = StudentGrade.fromJson({
      'student': {'id': 5, 'fullName': 'Бегайым'},
      'gradedWorks': 3,
      'finalPercent': 104.6,
    });
    final empty = StudentGrade.fromJson({});

    expect(g.studentId, 5);
    expect(g.studentName, 'Бегайым');
    expect(g.percent, 100);
    expect(g.hasWorks, isTrue);
    expect(empty.hasWorks, isFalse);
    expect(empty.finalPercent, isNull);
  });

  test('should_read_balance_and_journal_when_payments_are_parsed', () {
    final p = MyPayments.fromJson({
      'balance': {
        'totalCharged': 48500,
        'totalPaid': 11500.5,
        'debt': 36999.5,
        'currency': 'KGS',
      },
      'entries': {
        'items': [
          {
            'id': 1,
            'kind': 'PAYMENT',
            'amount': 1500,
            'currency': 'KGS',
            'description': 'Оплата за семестр',
            'createdAt': '2026-12-14T10:00:00Z',
          },
          {'id': 2, 'kind': 'CHARGE', 'amount': 45000},
        ],
        'page': 0,
        'size': 20,
        'total': 2,
      },
    });

    expect(p.balance.debt, 36999.5);
    expect(p.entries.items, hasLength(2));
    expect(p.entries.items.first.isPayment, isTrue);
    expect(p.entries.items.last.isPayment, isFalse);
    expect(p.entries.items.last.currency, 'KGS');
  });

  test('should_parse_course_and_material_when_fields_are_present', () {
    final c = Course.fromJson({
      'id': 4,
      'subjectName': 'Английский язык',
      'groupCode': 'D-23-2',
      'teacherId': 9,
      'teacherName': 'Иванова',
    });
    final m = CourseMaterial.fromJson({
      'id': 1,
      'title': 'Учебник',
      'kind': 'FILE',
      'url': 'https://example.org/book.pdf',
    });

    expect(c.id, 4);
    expect(c.teacherId, 9);
    expect(Course.fromJson(c.toJson()).groupCode, 'D-23-2');
    expect(m.isFile, isTrue);
    expect(CourseMaterial.fromJson(m.toJson()).url, m.url);
  });

  test('should_format_date_with_zero_padding_when_sent_to_server', () {
    expect(LearningApi.isoDate(DateTime(2026, 3, 7)), '2026-03-07');
  });
}
