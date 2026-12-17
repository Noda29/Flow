/// Models of «Обучение». Contract: frontend/src/api/generated/model/
/// (`ScheduleResponse`, `LessonResponse`, `CourseResponse`,
/// `StudentGradeResponse`, `MaterialResponse`, `MyPaymentsResponse`).
library;

import '../../../../core/api/page_response.dart';

int _int(Object? value) => (value as num?)?.toInt() ?? 0;

double _double(Object? value) => (value as num?)?.toDouble() ?? 0;

DateTime? _date(Object? value) =>
    value is String ? DateTime.tryParse(value)?.toLocal() : null;

/// `SchedulePeriod`: one day or the week around the date.
enum SchedulePeriod {
  day('DAY'),
  week('WEEK');

  const SchedulePeriod(this.code);

  final String code;

  /// Days the ‹ › arrows move.
  int get step => this == day ? 1 : 7;
}

/// `LessonResponse`: one lesson of the schedule.
class Lesson {
  const Lesson({
    required this.id,
    required this.type,
    required this.subjectName,
    this.startsAt,
    this.endsAt,
    this.topic,
    this.groupCode,
    this.roomCode,
    this.teacherName,
  });

  final int id;

  /// `LECTURE` / `PRACTICE` / `LAB_WORK` / `EXAM`.
  final String type;
  final String subjectName;
  final DateTime? startsAt;
  final DateTime? endsAt;
  final String? topic;
  final String? groupCode;
  final String? roomCode;
  final String? teacherName;

  factory Lesson.fromJson(Map<String, dynamic> json) => Lesson(
    id: _int(json['id']),
    type: json['type'] as String? ?? '',
    subjectName: json['subjectName'] as String? ?? '',
    startsAt: _date(json['startsAt']),
    endsAt: _date(json['endsAt']),
    topic: json['topic'] as String?,
    groupCode: json['groupCode'] as String?,
    roomCode: json['roomCode'] as String?,
    teacherName: json['teacherName'] as String?,
  );

  Map<String, dynamic> toJson() => {
    'id': id,
    'type': type,
    'subjectName': subjectName,
    'startsAt': startsAt?.toUtc().toIso8601String(),
    'endsAt': endsAt?.toUtc().toIso8601String(),
    'topic': topic,
    'groupCode': groupCode,
    'roomCode': roomCode,
    'teacherName': teacherName,
  };
}

/// `ScheduleResponse` of `GET /api/schedule`: lessons sorted by start.
class Schedule {
  const Schedule({required this.lessons});

  final List<Lesson> lessons;

  factory Schedule.fromJson(Map<String, dynamic> json) {
    final raw = json['lessons'];
    final lessons = raw is List
        ? raw.whereType<Map<String, dynamic>>().map(Lesson.fromJson).toList()
        : <Lesson>[];
    // The server does not promise an order; the web sorts by start too.
    lessons.sort((a, b) {
      final x = a.startsAt;
      final y = b.startsAt;
      if (x == null || y == null) return x == null ? (y == null ? 0 : 1) : -1;
      return x.compareTo(y);
    });
    return Schedule(lessons: lessons);
  }

  Map<String, dynamic> toJson() => {
    'lessons': [for (final l in lessons) l.toJson()],
  };
}

/// `CourseResponse` of `GET /api/courses/my`: a subject taught to a group.
class Course {
  const Course({
    required this.id,
    required this.subjectName,
    this.groupCode,
    this.teacherId,
    this.teacherName,
  });

  final int id;
  final String subjectName;
  final String? groupCode;
  final int? teacherId;
  final String? teacherName;

  factory Course.fromJson(Map<String, dynamic> json) => Course(
    id: _int(json['id']),
    subjectName: json['subjectName'] as String? ?? '',
    groupCode: json['groupCode'] as String?,
    teacherId: (json['teacherId'] as num?)?.toInt(),
    teacherName: json['teacherName'] as String?,
  );

  Map<String, dynamic> toJson() => {
    'id': id,
    'subjectName': subjectName,
    'groupCode': groupCode,
    'teacherId': teacherId,
    'teacherName': teacherName,
  };
}

/// `StudentGradeResponse`: final result of one student in one course.
class StudentGrade {
  const StudentGrade({
    required this.studentName,
    required this.gradedWorks,
    this.studentId,
    this.finalPercent,
  });

  final int? studentId;
  final String studentName;
  final int gradedWorks;

  /// Null while nothing is graded.
  final double? finalPercent;

  bool get hasWorks => gradedWorks > 0;

  /// 0..100 for the bar (the server value may be out of range).
  int get percent => (finalPercent ?? 0).clamp(0, 100).round();

  factory StudentGrade.fromJson(Map<String, dynamic> json) {
    final student = json['student'];
    final person = student is Map<String, dynamic>
        ? student
        : const <String, dynamic>{};
    return StudentGrade(
      studentId: (person['id'] as num?)?.toInt(),
      studentName: person['fullName'] as String? ?? '',
      gradedWorks: _int(json['gradedWorks']),
      finalPercent: (json['finalPercent'] as num?)?.toDouble(),
    );
  }

  Map<String, dynamic> toJson() => {
    'student': {'id': studentId, 'fullName': studentName},
    'gradedWorks': gradedWorks,
    'finalPercent': finalPercent,
  };
}

/// `MaterialResponse`: a link or a file of a course.
class CourseMaterial {
  const CourseMaterial({
    required this.id,
    required this.title,
    required this.kind,
    required this.url,
    this.author,
    this.createdAt,
  });

  final int id;
  final String title;

  /// `LINK` / `FILE`.
  final String kind;
  final String url;
  final String? author;
  final DateTime? createdAt;

  bool get isFile => kind == 'FILE';

  factory CourseMaterial.fromJson(Map<String, dynamic> json) => CourseMaterial(
    id: _int(json['id']),
    title: json['title'] as String? ?? '',
    kind: json['kind'] as String? ?? 'LINK',
    url: json['url'] as String? ?? '',
    author: json['author'] as String?,
    createdAt: _date(json['createdAt']),
  );

  Map<String, dynamic> toJson() => {
    'id': id,
    'title': title,
    'kind': kind,
    'url': url,
    'author': author,
    'createdAt': createdAt?.toUtc().toIso8601String(),
  };
}

/// `BalanceResponse`: what was charged, paid and is still owed.
class Balance {
  const Balance({
    required this.totalCharged,
    required this.totalPaid,
    required this.debt,
    required this.currency,
  });

  final double totalCharged;
  final double totalPaid;
  final double debt;

  /// `KGS`.
  final String currency;

  factory Balance.fromJson(Map<String, dynamic> json) => Balance(
    totalCharged: _double(json['totalCharged']),
    totalPaid: _double(json['totalPaid']),
    debt: _double(json['debt']),
    currency: json['currency'] as String? ?? 'KGS',
  );

  Map<String, dynamic> toJson() => {
    'totalCharged': totalCharged,
    'totalPaid': totalPaid,
    'debt': debt,
    'currency': currency,
  };
}

/// `PaymentEntryResponse`: a charge or a payment in the journal.
class PaymentEntry {
  const PaymentEntry({
    required this.id,
    required this.kind,
    required this.amount,
    required this.currency,
    this.description,
    this.createdAt,
  });

  final int id;

  /// `CHARGE` / `PAYMENT`.
  final String kind;
  final double amount;
  final String currency;
  final String? description;
  final DateTime? createdAt;

  bool get isPayment => kind == 'PAYMENT';

  factory PaymentEntry.fromJson(Map<String, dynamic> json) => PaymentEntry(
    id: _int(json['id']),
    kind: json['kind'] as String? ?? 'CHARGE',
    amount: _double(json['amount']),
    currency: json['currency'] as String? ?? 'KGS',
    description: json['description'] as String?,
    createdAt: _date(json['createdAt']),
  );

  Map<String, dynamic> toJson() => {
    'id': id,
    'kind': kind,
    'amount': amount,
    'currency': currency,
    'description': description,
    'createdAt': createdAt?.toUtc().toIso8601String(),
  };
}

/// `MyPaymentsResponse` of `GET /api/payments/my`.
class MyPayments {
  const MyPayments({required this.balance, required this.entries});

  final Balance balance;
  final PageResponse<PaymentEntry> entries;

  factory MyPayments.fromJson(Map<String, dynamic> json) => MyPayments(
    balance: Balance.fromJson(
      json['balance'] is Map<String, dynamic>
          ? json['balance'] as Map<String, dynamic>
          : const <String, dynamic>{},
    ),
    entries: PageResponse.fromJson(
      json['entries'] is Map<String, dynamic>
          ? json['entries'] as Map<String, dynamic>
          : const <String, dynamic>{},
      PaymentEntry.fromJson,
    ),
  );
}
