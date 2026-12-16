import 'task_json.dart';
import 'task_kind.dart';
import 'task_person.dart';

/// `StudentTaskResponse` of `GET /api/tasks/my`: one assignment of the student.
class StudentTask {
  const StudentTask({
    required this.taskId,
    required this.title,
    required this.status,
    this.kind,
    this.courseId,
    this.subjectName,
    this.deadline,
    this.overdue = false,
    this.score,
    this.maxScore,
    this.author,
    this.assignees = const [],
  });

  final int taskId;

  /// Null when the server sends a kind this app does not know yet.
  final TaskKind? kind;
  final String title;
  final int? courseId;
  final String? subjectName;
  final DateTime? deadline;
  final bool overdue;

  /// `TODO` / `IN_PROGRESS` / `SUBMITTED` / `DONE`; see `EntityStyles.taskStatus`.
  final String status;
  final double? score;
  final double? maxScore;
  final TaskPerson? author;

  /// The team of a group task (empty for the other kinds).
  final List<TaskPerson> assignees;

  /// Label of the status button, or null when the student has nothing to do.
  String? get advanceLabel => advanceLabelFor(status, kind);

  factory StudentTask.fromJson(Map<String, dynamic> json) => StudentTask(
    taskId: (json['taskId'] as num?)?.toInt() ?? 0,
    kind: TaskKind.tryParse(json['kind'] as String?),
    title: json['title'] as String? ?? '',
    courseId: (json['courseId'] as num?)?.toInt(),
    subjectName: json['subjectName'] as String?,
    deadline: parseInstant(json['deadline']),
    overdue: json['overdue'] as bool? ?? false,
    status: json['status'] as String? ?? 'TODO',
    score: parseAmount(json['score']),
    maxScore: parseAmount(json['maxScore']),
    author: parsePerson(json['author']),
    assignees: parsePeople(json['assignees']),
  );

  Map<String, dynamic> toJson() => {
    'taskId': taskId,
    'kind': kind?.code,
    'title': title,
    'courseId': courseId,
    'subjectName': subjectName,
    'deadline': deadline?.toUtc().toIso8601String(),
    'overdue': overdue,
    'status': status,
    'score': score,
    'maxScore': maxScore,
    'author': author?.toJson(),
    'assignees': [for (final person in assignees) person.toJson()],
  };
}
