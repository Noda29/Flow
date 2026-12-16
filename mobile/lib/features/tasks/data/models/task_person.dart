/// `PersonResponse`: the author, an assignee or a student of a task.
class TaskPerson {
  const TaskPerson({required this.id, required this.fullName});

  final int id;
  final String fullName;

  factory TaskPerson.fromJson(Map<String, dynamic> json) => TaskPerson(
    id: (json['id'] as num?)?.toInt() ?? 0,
    fullName: json['fullName'] as String? ?? '',
  );

  Map<String, dynamic> toJson() => {'id': id, 'fullName': fullName};
}
