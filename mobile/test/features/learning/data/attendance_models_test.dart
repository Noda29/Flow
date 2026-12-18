import 'package:flow_mobile/features/learning/data/models/attendance_models.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('should_parse_courses_and_history_when_my_attendance_is_loaded', () {
    final my = MyAttendance.fromJson({
      'overall': {
        'total': 4,
        'present': 2,
        'late': 1,
        'excused': 0,
        'absent': 1,
        'percent': 75,
      },
      'courses': [
        {
          'courseId': 3,
          'subjectName': 'Базы данных',
          'teacherName': 'Айдар Асакеев',
          'summary': {'total': 4, 'absent': 1, 'percent': 75},
        },
        {
          'courseId': 4,
          'subjectName': 'Английский язык',
          'summary': {'total': 0, 'percent': null},
        },
      ],
      'history': [
        {
          'lessonId': 10,
          'courseId': 3,
          'subjectName': 'Базы данных',
          'type': 'LAB_WORK',
          'startsAt': '2026-12-14T03:00:00Z',
          'status': 'LATE',
          'note': 'Опоздание на 15 минут',
        },
      ],
    });

    expect(my.overall.percent, 75);
    expect(my.overall.late, 1);
    expect(my.courses.first.teacherName, 'Айдар Асакеев');
    expect(my.courses.last.summary.percent, isNull);
    expect(my.history.single.status, 'LATE');
    expect(my.history.single.startsAt, DateTime.utc(2026, 12, 14, 3).toLocal());
  });

  test('should_keep_unmarked_student_without_status_when_sheet_is_parsed', () {
    final sheet = LessonAttendance.fromJson({
      'lessonId': 10,
      'students': [
        {'studentId': 1, 'fullName': 'Асанова', 'status': 'PRESENT'},
        {'studentId': 2, 'fullName': 'Борисов', 'status': null},
      ],
    });

    expect(sheet.students.first.status, 'PRESENT');
    expect(sheet.students.last.status, isNull);
  });

  test('should_send_status_and_kept_note_when_mark_is_serialised', () {
    const mark = AttendanceMark(
      studentId: 7,
      status: 'EXCUSED',
      note: 'справка',
    );

    expect(mark.toJson(), {
      'studentId': 7,
      'status': 'EXCUSED',
      'note': 'справка',
    });
  });

  test('should_default_to_empty_lists_when_fields_are_missing', () {
    final course = CourseAttendance.fromJson({'courseId': 3});

    expect(course.lessons, isEmpty);
    expect(course.students, isEmpty);
  });
}
