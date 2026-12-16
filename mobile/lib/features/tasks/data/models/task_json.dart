import 'task_person.dart';

/// Small readers shared by the task models. The backend sends instants as
/// ISO-8601 (UTC) and BigDecimal amounts as JSON numbers.
DateTime? parseInstant(Object? value) =>
    value is String ? DateTime.tryParse(value)?.toLocal() : null;

double? parseAmount(Object? value) => value is num ? value.toDouble() : null;

TaskPerson? parsePerson(Object? value) =>
    value is Map<String, dynamic> ? TaskPerson.fromJson(value) : null;

List<TaskPerson> parsePeople(Object? value) => value is List
    ? value
          .whereType<Map<String, dynamic>>()
          .map(TaskPerson.fromJson)
          .toList(growable: false)
    : const <TaskPerson>[];
