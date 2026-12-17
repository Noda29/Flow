/// `CreatePersonalTaskRequest` of `POST /api/tasks/personal`.
/// Limits come from the backend: title ≤ 200 chars, description ≤ 4000.
class NewPersonalTask {
  const NewPersonalTask({required this.title, this.description, this.deadline});

  static const int titleMaxLength = 200;
  static const int descriptionMaxLength = 4000;

  final String title;
  final String? description;

  /// Local time; sent as a UTC instant (the backend wants an explicit offset).
  final DateTime? deadline;

  Map<String, dynamic> toJson() => {
    'title': title,
    'description': ?description,
    'deadline': ?deadline?.toUtc().toIso8601String(),
  };
}
