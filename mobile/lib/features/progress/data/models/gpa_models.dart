/// `CourseGpaResponse`: one course of the GPA.
class CourseGpa {
  const CourseGpa({
    required this.courseId,
    required this.subjectName,
    this.finalPercent,
    this.points,
  });

  final int courseId;
  final String subjectName;

  /// Final percent of the course; null while nothing is graded.
  final double? finalPercent;

  /// Points on the GPA scale; null while nothing is graded.
  final double? points;

  bool get isGraded => points != null;

  factory CourseGpa.fromJson(Map<String, dynamic> json) => CourseGpa(
    courseId: (json['courseId'] as num?)?.toInt() ?? 0,
    subjectName: json['subjectName'] as String? ?? '',
    finalPercent: (json['finalPercent'] as num?)?.toDouble(),
    points: (json['points'] as num?)?.toDouble(),
  );

  Map<String, dynamic> toJson() => {
    'courseId': courseId,
    'subjectName': subjectName,
    'finalPercent': finalPercent,
    'points': points,
  };
}

/// `GpaResponse` of `GET /api/grades/my/gpa`: the 4.0 scale average over the
/// courses that have grades.
class GpaSummary {
  const GpaSummary({
    this.gpa,
    this.maxPoints = defaultMaxPoints,
    this.courses = const [],
  });

  static const double defaultMaxPoints = 4;

  /// Null until at least one course has a grade.
  final double? gpa;
  final double maxPoints;
  final List<CourseGpa> courses;

  bool get hasGpa => gpa != null;

  factory GpaSummary.fromJson(Map<String, dynamic> json) {
    final raw = json['courses'];
    return GpaSummary(
      gpa: (json['gpa'] as num?)?.toDouble(),
      maxPoints: (json['maxPoints'] as num?)?.toDouble() ?? defaultMaxPoints,
      courses: raw is List
          ? raw
                .whereType<Map<String, dynamic>>()
                .map(CourseGpa.fromJson)
                .toList(growable: false)
          : const <CourseGpa>[],
    );
  }

  Map<String, dynamic> toJson() => {
    'gpa': gpa,
    'maxPoints': maxPoints,
    'courses': [for (final c in courses) c.toJson()],
  };
}

/// `3` → `3,0`, `3.33` → `3,33`, null → `—`.
String formatGpaPoints(double? value) {
  if (value == null) return '—';
  final text = value == value.roundToDouble()
      ? value.toStringAsFixed(1)
      : value.toString();
  return text.replaceAll('.', ',');
}
