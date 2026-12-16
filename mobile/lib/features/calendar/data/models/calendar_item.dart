import 'calendar_json.dart';

/// What a row of the calendar is. Anything the server may add later is
/// [other]: it is shown like an event, with its own `subtype` as the label.
enum CalendarItemKind {
  lesson('LESSON'),
  taskDeadline('TASK_DEADLINE'),
  event('EVENT'),
  other('');

  const CalendarItemKind(this.apiName);

  final String apiName;

  static CalendarItemKind fromApi(Object? value) {
    for (final kind in values) {
      if (kind.apiName == value) return kind;
    }
    return other;
  }
}

/// `CalendarItemResponse`: one row of the timeline of the signed-in user: a
/// lesson, the deadline of a task or an event.
class CalendarItem {
  const CalendarItem({
    required this.kind,
    required this.sourceId,
    required this.title,
    this.subtype,
    this.startsAt,
    this.endsAt,
    this.description,
  });

  /// What a row shows as its title when the server has none.
  static const String untitled = 'Без названия';

  /// `subtype` of an event: who it is for.
  static const String personalScope = 'PERSONAL';
  static const String groupScope = 'GROUP';
  static const String collegeScope = 'COLLEGE';

  final CalendarItemKind kind;

  /// Id of the lesson, the task or the event (unique within one [kind]).
  final int sourceId;
  final String title;

  /// The type of a lesson (`LECTURE`…), the kind of a task (`PERSONAL`,
  /// `TEACHER`, `GROUP`) or the scope of an event (`PERSONAL`, `GROUP`,
  /// `COLLEGE`).
  final String? subtype;

  /// In the phone's time zone, like the web page.
  final DateTime? startsAt;
  final DateTime? endsAt;

  /// Only events have one.
  final String? description;

  factory CalendarItem.fromJson(Map<String, dynamic> json) => CalendarItem(
    kind: CalendarItemKind.fromApi(json['itemType']),
    sourceId: wholeNumber(json['sourceId']),
    title: nonBlank(json['title']) ?? untitled,
    subtype: nonBlank(json['subtype']),
    startsAt: parseInstant(json['startsAt']),
    endsAt: parseInstant(json['endsAt']),
    description: nonBlank(json['description']),
  );

  /// Unique among the rows of one answer (ids repeat between kinds).
  String get key => '${kind.name}-$sourceId';

  bool get isEvent => kind == CalendarItemKind.event;

  /// An event of the signed-in student, the only rows the app lets them
  /// change: a personal event is seen by its owner alone, while for group
  /// and college events the calendar does not say who published them.
  bool get isPersonalEvent => isEvent && subtype == personalScope;

  /// Starts and ends at the same moment (the deadline of a task).
  bool get isInstant => endsAt == null || endsAt == startsAt;
}
