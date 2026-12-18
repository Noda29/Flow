import 'risk.dart';

/// `RadarStudentResponseRiskStatus`: how urgently the curator should look at
/// a student. Declared from the most to the least urgent (server order).
enum RadarStatus {
  critical('CRITICAL', 'Критично'),
  attention('ATTENTION', 'Внимание'),
  ok('OK', 'Норма');

  const RadarStatus(this.code, this.label);

  /// Value in JSON.
  final String code;

  /// Russian label (same as the web `RADAR_STATUSES`).
  final String label;

  /// Unknown values count as [ok]: never raise a false alarm.
  static RadarStatus parse(String? code) =>
      values.firstWhere((s) => s.code == code, orElse: () => RadarStatus.ok);
}

/// `RadarStudentResponse`: one student of the radar.
class RadarStudent {
  const RadarStudent({
    required this.studentId,
    required this.fullName,
    required this.email,
    required this.status,
    this.groupCode,
    this.highRiskTasksCount = 0,
    this.maxRiskProbability = 0,
    this.attendancePercent,
    this.tuitionDebt = 0,
    this.currency = 'KGS',
    this.factors = const [],
  });

  final int studentId;
  final String fullName;
  final String email;
  final String? groupCode;
  final int highRiskTasksCount;

  /// Highest ML risk over open tasks, 0..1.
  final double maxRiskProbability;

  /// Whole percent, or null while nothing is marked (shown as «—»).
  final int? attendancePercent;
  final double tuitionDebt;
  final String currency;
  final RadarStatus status;

  /// Why the student got the status: «2 задачи с высоким риском», ...
  final List<String> factors;

  /// [maxRiskProbability] in whole percent, clamped to 0..100.
  int get riskPercent {
    if (maxRiskProbability.isNaN) return 0;
    return (maxRiskProbability.clamp(0.0, 1.0) * 100).round();
  }

  bool get hasDebt => tuitionDebt.isFinite && tuitionDebt > 0;

  factory RadarStudent.fromJson(Map<String, dynamic> json) => RadarStudent(
    studentId: (json['studentId'] as num?)?.toInt() ?? 0,
    fullName: json['fullName'] as String? ?? '',
    email: json['email'] as String? ?? '',
    groupCode: json['groupCode'] as String?,
    highRiskTasksCount: (json['highRiskTasksCount'] as num?)?.toInt() ?? 0,
    maxRiskProbability: (json['maxRiskProbability'] as num?)?.toDouble() ?? 0,
    attendancePercent: (json['attendancePercent'] as num?)?.toInt(),
    tuitionDebt: (json['tuitionDebt'] as num?)?.toDouble() ?? 0,
    currency: json['currency'] as String? ?? 'KGS',
    status: RadarStatus.parse(json['riskStatus'] as String?),
    factors: parseReasons(json['factors']),
  );

  Map<String, dynamic> toJson() => {
    'studentId': studentId,
    'fullName': fullName,
    'email': email,
    'groupCode': groupCode,
    'highRiskTasksCount': highRiskTasksCount,
    'maxRiskProbability': maxRiskProbability,
    'attendancePercent': attendancePercent,
    'tuitionDebt': tuitionDebt,
    'currency': currency,
    'riskStatus': status.code,
    'factors': factors,
  };
}

/// `RadarSummaryResponse`: counters for the header.
class RadarSummary {
  const RadarSummary({
    this.totalStudents = 0,
    this.criticalCount = 0,
    this.attentionCount = 0,
    this.okCount = 0,
  });

  final int totalStudents;
  final int criticalCount;
  final int attentionCount;
  final int okCount;

  int countOf(RadarStatus status) => switch (status) {
    RadarStatus.critical => criticalCount,
    RadarStatus.attention => attentionCount,
    RadarStatus.ok => okCount,
  };

  factory RadarSummary.fromJson(Map<String, dynamic> json) => RadarSummary(
    totalStudents: (json['totalStudents'] as num?)?.toInt() ?? 0,
    criticalCount: (json['criticalCount'] as num?)?.toInt() ?? 0,
    attentionCount: (json['attentionCount'] as num?)?.toInt() ?? 0,
    okCount: (json['okCount'] as num?)?.toInt() ?? 0,
  );

  Map<String, dynamic> toJson() => {
    'totalStudents': totalStudents,
    'criticalCount': criticalCount,
    'attentionCount': attentionCount,
    'okCount': okCount,
  };
}

/// `RiskRadarResponse` of `GET /api/assistant/curator/risk-radar`: students
/// sorted by the server (CRITICAL → ATTENTION → OK, then by risk).
class RiskRadar {
  const RiskRadar({
    this.summary = const RadarSummary(),
    this.students = const [],
  });

  final RadarSummary summary;
  final List<RadarStudent> students;

  /// Students with [status], or all of them when it is null.
  List<RadarStudent> filtered(RadarStatus? status) => status == null
      ? students
      : students.where((s) => s.status == status).toList(growable: false);

  factory RiskRadar.fromJson(Map<String, dynamic> json) => RiskRadar(
    summary: json['summary'] is Map<String, dynamic>
        ? RadarSummary.fromJson(json['summary'] as Map<String, dynamic>)
        : const RadarSummary(),
    students: json['students'] is List
        ? (json['students'] as List)
              .whereType<Map<String, dynamic>>()
              .map(RadarStudent.fromJson)
              .toList(growable: false)
        : const [],
  );

  Map<String, dynamic> toJson() => {
    'summary': summary.toJson(),
    'students': [for (final s in students) s.toJson()],
  };
}
