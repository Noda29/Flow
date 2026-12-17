import 'dart:math' as math;

import 'task_json.dart';
import 'task_kind.dart';

/// `AuthoredTaskResponse` of `GET /api/tasks/authored`: a task of the teacher
/// with the progress of its submissions.
class AuthoredTask {
  const AuthoredTask({
    required this.taskId,
    required this.title,
    this.kind,
    this.courseId,
    this.subjectName,
    this.deadline,
    this.assigned = 0,
    this.submitted = 0,
    this.done = 0,
  });

  final int taskId;
  final TaskKind? kind;
  final String title;
  final int? courseId;
  final String? subjectName;
  final DateTime? deadline;
  final int assigned;

  /// Works waiting for the teacher («На проверке»).
  final int submitted;
  final int done;

  /// «Готово» never exceeds «назначено»: a broken count must not show «17 из 5».
  int get doneCapped => math.min(done, assigned);

  factory AuthoredTask.fromJson(Map<String, dynamic> json) => AuthoredTask(
    taskId: (json['taskId'] as num?)?.toInt() ?? 0,
    kind: TaskKind.tryParse(json['kind'] as String?),
    title: json['title'] as String? ?? '',
    courseId: (json['courseId'] as num?)?.toInt(),
    subjectName: json['subjectName'] as String?,
    deadline: parseInstant(json['deadline']),
    assigned: (json['assigned'] as num?)?.toInt() ?? 0,
    submitted: (json['submitted'] as num?)?.toInt() ?? 0,
    done: (json['done'] as num?)?.toInt() ?? 0,
  );

  Map<String, dynamic> toJson() => {
    'taskId': taskId,
    'kind': kind?.code,
    'title': title,
    'courseId': courseId,
    'subjectName': subjectName,
    'deadline': deadline?.toUtc().toIso8601String(),
    'assigned': assigned,
    'submitted': submitted,
    'done': done,
  };
}
