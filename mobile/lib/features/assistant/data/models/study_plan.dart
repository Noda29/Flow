import 'risk.dart';

/// `PlanMode`: in which order open tasks are spread over the days.
enum PlanMode {
  highestRisk('HIGHEST_RISK', 'Сначала рискованные'),
  earliestDeadline('EARLIEST_DEADLINE', 'Сначала ближайший срок');

  const PlanMode(this.code, this.label);

  final String code;
  final String label;

  static PlanMode? tryParse(String? code) {
    for (final mode in values) {
      if (mode.code == code) return mode;
    }
    return null;
  }
}

/// Query of `GET /api/assistant/plan` (`PlanParams`). The server defaults are
/// HIGHEST_RISK, 7 days and 2 tasks per day; it accepts days 1..31, perDay 1..10.
class PlanParams {
  const PlanParams({
    this.mode = PlanMode.highestRisk,
    this.days = defaultDays,
    this.perDay = defaultPerDay,
  });

  static const int defaultDays = 7;
  static const int defaultPerDay = 2;

  final PlanMode mode;
  final int days;
  final int perDay;

  PlanParams copyWith({PlanMode? mode, int? days, int? perDay}) => PlanParams(
    mode: mode ?? this.mode,
    days: days ?? this.days,
    perDay: perDay ?? this.perDay,
  );

  /// Query parameters of `GET /api/assistant/plan`.
  Map<String, dynamic> toQuery() => {
    'mode': mode.code,
    'days': days,
    'perDay': perDay,
  };

  /// The same values as text: `ExecuteRequest.params` is `{string: string}`,
  /// so «Составить план» builds the plan the screen shows.
  Map<String, String> toActionParams() => {
    'mode': mode.code,
    'days': '$days',
    'perDay': '$perDay',
  };

  @override
  bool operator ==(Object other) =>
      other is PlanParams &&
      other.mode == mode &&
      other.days == days &&
      other.perDay == perDay;

  @override
  int get hashCode => Object.hash(mode, days, perDay);
}

/// `PlanEntryResponse`: one task placed on a day (or left out of the plan).
class PlanEntry {
  const PlanEntry({
    required this.assignmentId,
    required this.taskId,
    required this.title,
    required this.fitsBeforeDeadline,
    this.deadline,
    this.risk,
    this.reasons = const [],
  });

  final int assignmentId;
  final int taskId;
  final String title;
  final DateTime? deadline;
  final RiskLevel? risk;

  /// False when the planned day is too close to (or after) the deadline.
  final bool fitsBeforeDeadline;

  /// Risk reasons of the task (see [Risk.reasons]).
  final List<String> reasons;

  factory PlanEntry.fromJson(Map<String, dynamic> json) => PlanEntry(
    assignmentId: (json['assignmentId'] as num?)?.toInt() ?? 0,
    taskId: (json['taskId'] as num?)?.toInt() ?? 0,
    title: json['title'] as String? ?? '',
    deadline: json['deadline'] is String
        ? DateTime.tryParse(json['deadline'] as String)?.toLocal()
        : null,
    risk: RiskLevel.tryParse(json['risk'] as String?),
    fitsBeforeDeadline: json['fitsBeforeDeadline'] as bool? ?? true,
    reasons: parseReasons(json['reasons']),
  );

  Map<String, dynamic> toJson() => {
    'assignmentId': assignmentId,
    'taskId': taskId,
    'title': title,
    'deadline': deadline?.toUtc().toIso8601String(),
    'risk': risk?.code,
    'fitsBeforeDeadline': fitsBeforeDeadline,
    'reasons': reasons,
  };
}

/// `PlannedDayResponse`: a calendar day (`LocalDate`, no time zone) and its tasks.
class PlannedDay {
  const PlannedDay({required this.day, required this.entries});

  /// Local midnight of the day; null if the server sent no date.
  final DateTime? day;
  final List<PlanEntry> entries;

  factory PlannedDay.fromJson(Map<String, dynamic> json) => PlannedDay(
    // `2030-01-02` has no offset, so tryParse already gives a local date.
    day: json['day'] is String
        ? DateTime.tryParse(json['day'] as String)
        : null,
    entries: _entries(json['entries']),
  );

  Map<String, dynamic> toJson() => {
    'day': day == null ? null : _isoDate(day!),
    'entries': [for (final e in entries) e.toJson()],
  };
}

/// `PlanResponse` of `GET /api/assistant/plan`.
class StudyPlan {
  const StudyPlan({
    required this.mode,
    required this.days,
    required this.unplanned,
  });

  final PlanMode mode;
  final List<PlannedDay> days;

  /// Tasks that did not fit into the chosen days.
  final List<PlanEntry> unplanned;

  /// Days that actually have tasks (the server also returns empty days).
  List<PlannedDay> get busyDays => [
    for (final d in days)
      if (d.entries.isNotEmpty) d,
  ];

  bool get isEmpty => busyDays.isEmpty && unplanned.isEmpty;

  factory StudyPlan.fromJson(Map<String, dynamic> json) {
    final rawDays = json['days'];
    return StudyPlan(
      mode: PlanMode.tryParse(json['mode'] as String?) ?? PlanMode.highestRisk,
      days: rawDays is List
          ? rawDays
                .whereType<Map<String, dynamic>>()
                .map(PlannedDay.fromJson)
                .toList(growable: false)
          : const [],
      unplanned: _entries(json['unplanned']),
    );
  }

  Map<String, dynamic> toJson() => {
    'mode': mode.code,
    'days': [for (final d in days) d.toJson()],
    'unplanned': [for (final e in unplanned) e.toJson()],
  };
}

List<PlanEntry> _entries(Object? raw) => raw is List
    ? raw
          .whereType<Map<String, dynamic>>()
          .map(PlanEntry.fromJson)
          .toList(growable: false)
    : const [];

String _isoDate(DateTime d) =>
    '${d.year.toString().padLeft(4, '0')}-'
    '${d.month.toString().padLeft(2, '0')}-'
    '${d.day.toString().padLeft(2, '0')}';
