/// `RiskResponseLevel`: how likely the student is to miss the deadline.
enum RiskLevel {
  low('LOW', 'Низкий риск'),
  medium('MEDIUM', 'Средний риск'),
  high('HIGH', 'Высокий риск');

  const RiskLevel(this.code, this.label);

  /// Value in JSON: `LOW` / `MEDIUM` / `HIGH`.
  final String code;

  /// Russian label for the UI (same as the web `RISK_LEVELS`).
  final String label;

  /// The level for [code], or null when the value is not a risk level.
  static RiskLevel? tryParse(String? code) {
    for (final level in values) {
      if (level.code == code) return level;
    }
    return null;
  }
}

/// `RiskResponseScorer`: which model produced the estimate.
enum RiskScorer {
  ruleBased('RULE_BASED', 'по правилам'),
  onnx('ONNX', 'ML-модель');

  const RiskScorer(this.code, this.label);

  final String code;
  final String label;

  static RiskScorer? tryParse(String? code) {
    for (final scorer in values) {
      if (scorer.code == code) return scorer;
    }
    return null;
  }
}

/// `RiskResponse` of `GET /api/assistant/risks`: one open task of the student,
/// the list is sorted by the server with the riskiest first.
class Risk {
  const Risk({
    required this.assignmentId,
    required this.taskId,
    required this.title,
    required this.probability,
    required this.level,
    this.deadline,
    this.scorer,
    this.scoredAt,
    this.reasons = const [],
  });

  final int assignmentId;
  final int taskId;
  final String title;

  /// Probability of missing the deadline, 0..1.
  final double probability;
  final RiskLevel level;
  final DateTime? deadline;
  final RiskScorer? scorer;
  final DateTime? scoredAt;

  /// Why the task is risky: up to three short Russian phrases from the
  /// server, the most important first (empty for a calm task).
  final List<String> reasons;

  /// [probability] in whole percent, clamped to 0..100. NaN (`round()` would
  /// throw on it) counts as 0; ±infinity is clamped like any other value.
  int get percent {
    if (probability.isNaN) return 0;
    return (probability.clamp(0.0, 1.0) * 100).round();
  }

  factory Risk.fromJson(Map<String, dynamic> json) => Risk(
    assignmentId: (json['assignmentId'] as num?)?.toInt() ?? 0,
    taskId: (json['taskId'] as num?)?.toInt() ?? 0,
    title: json['title'] as String? ?? '',
    probability: (json['probability'] as num?)?.toDouble() ?? 0,
    // Same fallback as the web page: an unknown level is shown as low.
    level: RiskLevel.tryParse(json['level'] as String?) ?? RiskLevel.low,
    deadline: _parseInstant(json['deadline']),
    scorer: RiskScorer.tryParse(json['scorer'] as String?),
    scoredAt: _parseInstant(json['scoredAt']),
    reasons: parseReasons(json['reasons']),
  );

  Map<String, dynamic> toJson() => {
    'assignmentId': assignmentId,
    'taskId': taskId,
    'title': title,
    'deadline': deadline?.toUtc().toIso8601String(),
    'probability': probability,
    'level': level.code,
    'scorer': scorer?.code,
    'scoredAt': scoredAt?.toUtc().toIso8601String(),
    'reasons': reasons,
  };
}

/// `reasons: string[]` of risk and plan DTOs; anything else gives an empty list.
List<String> parseReasons(Object? value) => value is List
    ? value.whereType<String>().toList(growable: false)
    : const [];

/// ISO-8601 instant (UTC on the wire) shown in local time.
DateTime? _parseInstant(Object? value) =>
    value is String ? DateTime.tryParse(value)?.toLocal() : null;
