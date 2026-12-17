/// Small readers shared by the feed models. The backend sends instants as
/// ISO-8601 (UTC) strings.
DateTime? parseInstant(Object? value) =>
    value is String ? DateTime.tryParse(value)?.toLocal() : null;

/// [value] when it is a string with something in it, else null.
String? nonBlank(Object? value) =>
    value is String && value.trim().isNotEmpty ? value : null;
