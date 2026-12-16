/// What the form sends to create or change an event (`EventRequest`,
/// `EditEventRequest`).
class EventInput {
  const EventInput({
    required this.title,
    this.description,
    required this.startsAt,
    required this.endsAt,
  });

  final String title;

  /// Null when the student wrote none: the key is left out, which also clears
  /// the description of an event that had one.
  final String? description;
  final DateTime startsAt;
  final DateTime endsAt;

  /// The server reads the instants with their offset: they go in UTC.
  Map<String, dynamic> toJson() => {
    'title': title,
    'description': ?description,
    'startsAt': startsAt.toUtc().toIso8601String(),
    'endsAt': endsAt.toUtc().toIso8601String(),
  };
}
