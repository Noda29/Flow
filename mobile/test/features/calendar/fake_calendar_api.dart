import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/features/calendar/data/calendar_api.dart';
import 'package:flow_mobile/features/calendar/data/models/calendar_item.dart';
import 'package:flow_mobile/features/calendar/data/models/event_input.dart';

/// The moment the tests pretend it is: Wednesday, 16 December 2026, 10:30.
final DateTime testNow = DateTime(2026, 12, 16, 10, 30);

/// A lesson (a LECTURE unless [type] says otherwise).
CalendarItem lessonOf(
  int id, {
  String? title,
  String? type = 'LECTURE',
  required DateTime startsAt,
  DateTime? endsAt,
}) => CalendarItem(
  kind: CalendarItemKind.lesson,
  sourceId: id,
  title: title ?? 'Занятие $id',
  subtype: type,
  startsAt: startsAt,
  endsAt: endsAt ?? startsAt.add(const Duration(minutes: 90)),
);

/// The deadline of a task: starts and ends at the same moment.
CalendarItem deadlineOf(
  int id, {
  String? title,
  String kind = 'TEACHER',
  required DateTime at,
}) => CalendarItem(
  kind: CalendarItemKind.taskDeadline,
  sourceId: id,
  title: title ?? 'Задача $id',
  subtype: kind,
  startsAt: at,
  endsAt: at,
);

/// An event: a personal one unless [scope] says otherwise.
CalendarItem eventOf(
  int id, {
  String? title,
  String scope = 'PERSONAL',
  String? description,
  required DateTime startsAt,
  DateTime? endsAt,
}) => CalendarItem(
  kind: CalendarItemKind.event,
  sourceId: id,
  title: title ?? 'Событие $id',
  subtype: scope,
  startsAt: startsAt,
  endsAt: endsAt ?? startsAt.add(const Duration(hours: 1)),
  description: description,
);

/// CalendarApi without HTTP: an in-memory backend that behaves like the real
/// one: a month holds what overlaps its days, the earliest first; a new event
/// is personal; a change or a delete of an event that is not there is 404.
///
/// * `failWith('items', error)` makes the call throw (after its gate, if any);
/// * `hold('items')` holds the call until the returned completer completes;
/// * the lists at the end say what the screens asked for.
class FakeCalendarApi implements CalendarApi {
  FakeCalendarApi({List<CalendarItem>? rows}) : _rows = [...?rows];

  final List<CalendarItem> _rows;
  final Map<String, Object> _errors = {};
  final Map<String, Completer<void>> _gates = {};

  /// The `from` and `to` of every month that was asked for.
  final List<({DateTime from, DateTime to})> itemCalls = [];
  final List<EventInput> created = [];
  final List<({int id, EventInput input})> updated = [];
  final List<int> deleted = [];

  int _nextId = 1000;

  /// What the server holds.
  List<CalendarItem> get stored => List.unmodifiable(_rows);

  /// Makes every call named [call] fail with [error]: `items`,
  /// `createPersonalEvent`, `updateEvent`, `deleteEvent`.
  void failWith(String call, Object error) => _errors[call] = error;

  void stopFailing(String call) => _errors.remove(call);

  /// Holds every call named [call] until the completer completes.
  Completer<void> hold(String call) => _gates[call] = Completer<void>();

  /// Somebody else adds a row (a teacher puts a lesson in, or the student
  /// does it on another device).
  void add(CalendarItem row) => _rows.add(row);

  /// The event disappears from the server without the student doing it.
  void drop(int eventId) => _rows.removeWhere(
    (row) => row.kind == CalendarItemKind.event && row.sourceId == eventId,
  );

  Future<void> _enter(String call) async {
    final gate = _gates[call];
    if (gate != null) await gate.future;
    final error = _errors[call];
    if (error != null) throw error;
  }

  int _indexOfEvent(int eventId) {
    final index = _rows.indexWhere(
      (row) => row.kind == CalendarItemKind.event && row.sourceId == eventId,
    );
    if (index < 0) {
      throw ApiException(
        message: 'Событие $eventId не найдено',
        statusCode: 404,
      );
    }
    return index;
  }

  @override
  Future<List<CalendarItem>> items({
    required DateTime from,
    required DateTime to,
  }) async {
    itemCalls.add((from: from, to: to));
    await _enter('items');
    final start = DateTime(from.year, from.month, from.day);
    final end = DateTime(to.year, to.month, to.day + 1);
    final inRange = _rows.where((row) {
      final startsAt = row.startsAt!;
      return startsAt.isBefore(end) &&
          !(row.endsAt ?? startsAt).isBefore(start);
    }).toList();
    inRange.sort((a, b) => a.startsAt!.compareTo(b.startsAt!));
    return List.unmodifiable(inRange);
  }

  @override
  Future<int> createPersonalEvent(EventInput event) async {
    created.add(event);
    await _enter('createPersonalEvent');
    final id = _nextId++;
    _rows.add(
      CalendarItem(
        kind: CalendarItemKind.event,
        sourceId: id,
        title: event.title,
        subtype: CalendarItem.personalScope,
        startsAt: event.startsAt,
        endsAt: event.endsAt,
        description: event.description,
      ),
    );
    return id;
  }

  @override
  Future<void> updateEvent(int eventId, EventInput event) async {
    updated.add((id: eventId, input: event));
    await _enter('updateEvent');
    final index = _indexOfEvent(eventId);
    _rows[index] = CalendarItem(
      kind: CalendarItemKind.event,
      sourceId: eventId,
      title: event.title,
      subtype: _rows[index].subtype,
      startsAt: event.startsAt,
      endsAt: event.endsAt,
      description: event.description,
    );
  }

  @override
  Future<void> deleteEvent(int eventId) async {
    deleted.add(eventId);
    await _enter('deleteEvent');
    _rows.removeAt(_indexOfEvent(eventId));
  }
}
