/// Models of «Посещаемость». Contract: frontend/src/api/generated/model/
/// (`MyAttendanceResponse`, `CourseAttendanceResponse`,
/// `LessonAttendanceResponse`, `MarkAttendanceRequest`).
library;

int _int(Object? value) => (value as num?)?.toInt() ?? 0;

DateTime? _date(Object? value) =>
    value is String ? DateTime.tryParse(value)?.toLocal() : null;

List<T> _list<T>(Object? json, T Function(Map<String, dynamic>) fromJson) =>
    json is List
    ? json.whereType<Map<String, dynamic>>().map(fromJson).toList()
    : <T>[];

/// Attendance statuses in the order the teacher picks them.
const List<String> attendanceStatuses = [
  'PRESENT',
  'LATE',
  'EXCUSED',
  'ABSENT',
];

/// `AttendanceSummaryResponse`: counters and the derived percentage.
/// [percent] is null while nothing countable is marked (shown as «—»).
class AttendanceSummary {
  const AttendanceSummary({
    this.total = 0,
    this.present = 0,
    this.late = 0,
    this.excused = 0,
    this.absent = 0,
    this.percent,
  });

  final int total;
  final int present;
  final int late;
  final int excused;
  final int absent;
  final int? percent;

  factory AttendanceSummary.fromJson(Map<String, dynamic>? json) {
    if (json == null) return const AttendanceSummary();
    return AttendanceSummary(
      total: _int(json['total']),
      present: _int(json['present']),
      late: _int(json['late']),
      excused: _int(json['excused']),
      absent: _int(json['absent']),
      percent: (json['percent'] as num?)?.toInt(),
    );
  }

  Map<String, dynamic> toJson() => {
    'total': total,
    'present': present,
    'late': late,
    'excused': excused,
    'absent': absent,
    'percent': percent,
  };
}

/// `CourseAttendanceSummaryResponse`: the student's summary in one course.
class CourseAttendanceSummary {
  const CourseAttendanceSummary({
    required this.courseId,
    required this.subjectName,
    required this.summary,
    this.teacherName,
  });

  final int courseId;
  final String subjectName;
  final String? teacherName;
  final AttendanceSummary summary;

  factory CourseAttendanceSummary.fromJson(Map<String, dynamic> json) =>
      CourseAttendanceSummary(
        courseId: _int(json['courseId']),
        subjectName: json['subjectName'] as String? ?? '',
        teacherName: json['teacherName'] as String?,
        summary: AttendanceSummary.fromJson(
          json['summary'] as Map<String, dynamic>?,
        ),
      );
}

/// `AttendanceHistoryEntryResponse`: one marked lesson of the student.
class AttendanceHistoryEntry {
  const AttendanceHistoryEntry({
    required this.lessonId,
    required this.courseId,
    required this.subjectName,
    required this.type,
    required this.status,
    this.startsAt,
    this.topic,
    this.note,
  });

  final int lessonId;
  final int courseId;
  final String subjectName;

  /// `LECTURE` / `PRACTICE` / `LAB_WORK` / `EXAM`.
  final String type;

  /// `PRESENT` / `LATE` / `EXCUSED` / `ABSENT`.
  final String status;
  final DateTime? startsAt;
  final String? topic;
  final String? note;

  factory AttendanceHistoryEntry.fromJson(Map<String, dynamic> json) =>
      AttendanceHistoryEntry(
        lessonId: _int(json['lessonId']),
        courseId: _int(json['courseId']),
        subjectName: json['subjectName'] as String? ?? '',
        type: json['type'] as String? ?? '',
        status: json['status'] as String? ?? '',
        startsAt: _date(json['startsAt']),
        topic: json['topic'] as String?,
        note: json['note'] as String?,
      );
}

/// `MyAttendanceResponse`: overall summary, per course and the history.
class MyAttendance {
  const MyAttendance({
    required this.overall,
    required this.courses,
    required this.history,
  });

  final AttendanceSummary overall;
  final List<CourseAttendanceSummary> courses;

  /// The latest lesson first.
  final List<AttendanceHistoryEntry> history;

  factory MyAttendance.fromJson(Map<String, dynamic> json) => MyAttendance(
    overall: AttendanceSummary.fromJson(
      json['overall'] as Map<String, dynamic>?,
    ),
    courses: _list(json['courses'], CourseAttendanceSummary.fromJson),
    history: _list(json['history'], AttendanceHistoryEntry.fromJson),
  );
}

/// `HeldLessonResponse`: a lesson that has started, with marks so far.
class HeldLesson {
  const HeldLesson({
    required this.lessonId,
    required this.type,
    required this.markedCount,
    this.startsAt,
    this.topic,
  });

  final int lessonId;
  final String type;
  final int markedCount;
  final DateTime? startsAt;
  final String? topic;

  factory HeldLesson.fromJson(Map<String, dynamic> json) => HeldLesson(
    lessonId: _int(json['lessonId']),
    type: json['type'] as String? ?? '',
    markedCount: _int(json['markedCount']),
    startsAt: _date(json['startsAt']),
    topic: json['topic'] as String?,
  );
}

/// `StudentAttendanceResponse`: one student's summary in a course.
class StudentAttendance {
  const StudentAttendance({
    required this.studentId,
    required this.fullName,
    required this.summary,
  });

  final int studentId;
  final String fullName;
  final AttendanceSummary summary;

  factory StudentAttendance.fromJson(Map<String, dynamic> json) =>
      StudentAttendance(
        studentId: _int(json['studentId']),
        fullName: json['fullName'] as String? ?? '',
        summary: AttendanceSummary.fromJson(
          json['summary'] as Map<String, dynamic>?,
        ),
      );
}

/// `CourseAttendanceResponse`: held lessons (latest first) and students.
class CourseAttendance {
  const CourseAttendance({
    required this.courseId,
    required this.lessons,
    required this.students,
  });

  final int courseId;
  final List<HeldLesson> lessons;
  final List<StudentAttendance> students;

  factory CourseAttendance.fromJson(Map<String, dynamic> json) =>
      CourseAttendance(
        courseId: _int(json['courseId']),
        lessons: _list(json['lessons'], HeldLesson.fromJson),
        students: _list(json['students'], StudentAttendance.fromJson),
      );
}

/// `StudentMarkResponse`: [status] is null while the student is not marked.
class StudentMark {
  const StudentMark({
    required this.studentId,
    required this.fullName,
    this.status,
    this.note,
  });

  final int studentId;
  final String fullName;
  final String? status;
  final String? note;

  factory StudentMark.fromJson(Map<String, dynamic> json) => StudentMark(
    studentId: _int(json['studentId']),
    fullName: json['fullName'] as String? ?? '',
    status: json['status'] as String?,
    note: json['note'] as String?,
  );
}

/// `LessonAttendanceResponse`: the attendance sheet of one lesson.
class LessonAttendance {
  const LessonAttendance({required this.lessonId, required this.students});

  final int lessonId;
  final List<StudentMark> students;

  factory LessonAttendance.fromJson(Map<String, dynamic> json) =>
      LessonAttendance(
        lessonId: _int(json['lessonId']),
        students: _list(json['students'], StudentMark.fromJson),
      );
}

/// `AttendanceMarkRequest`: one line of `PUT /api/lessons/{id}/attendance`.
/// The note is sent back unchanged: a PUT replaces it, so leaving it out
/// would erase a teacher's earlier comment.
class AttendanceMark {
  const AttendanceMark({
    required this.studentId,
    required this.status,
    this.note,
  });

  final int studentId;
  final String status;
  final String? note;

  Map<String, dynamic> toJson() => {
    'studentId': studentId,
    'status': status,
    'note': note,
  };
}
