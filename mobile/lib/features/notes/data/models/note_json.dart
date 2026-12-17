/// Small readers shared by the note models. The backend sends instants as
/// ISO-8601 (UTC) strings.
DateTime? parseInstant(Object? value) =>
    value is String ? DateTime.tryParse(value)?.toLocal() : null;

/// `tags` of a note: the strings of a JSON array (anything else is skipped).
/// The server keeps tags as a set and sends them in no fixed order (the same
/// note can come back with its tags swapped), so they are sorted: the tags of
/// a note look the same every time it is shown.
List<String> parseTagList(Object? value) => value is List
    ? (value.whereType<String>().toList()..sort()).toList(growable: false)
    : const <String>[];
