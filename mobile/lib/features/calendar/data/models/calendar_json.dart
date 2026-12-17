/// Small readers shared by the calendar models. The backend sends instants as
/// ISO-8601 (UTC) strings.
DateTime? parseInstant(Object? value) =>
    value is String ? DateTime.tryParse(value)?.toLocal() : null;

/// [value] when it is a string with something in it, else null.
String? nonBlank(Object? value) =>
    value is String && value.trim().isNotEmpty ? value : null;

/// [value] as a whole number, or 0 when the server sent something else.
int wholeNumber(Object? value) => value is num ? value.toInt() : 0;
