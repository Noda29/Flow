import 'task_json.dart';
import 'task_kind.dart';
import 'task_person.dart';

/// `AssignmentResponse`: one student's part of a task.
class TaskAssignment {
  const TaskAssignment({
    required this.student,
    required this.status,
    this.score,
    this.submissionLink,
    this.submissionComment,
  });

  final TaskPerson student;

  /// `TODO` / `IN_PROGRESS` / `SUBMITTED` / `DONE`.
  final String status;

  /// The backend hides the scores of other students from a student.
  final double? score;

  /// What the student handed in; the backend shows it only to the task's
  /// author and to the student himself.
  final String? submissionLink;
  final String? submissionComment;

  factory TaskAssignment.fromJson(Map<String, dynamic> json) => TaskAssignment(
    student:
        parsePerson(json['student']) ?? const TaskPerson(id: 0, fullName: ''),
    status: json['status'] as String? ?? 'TODO',
    score: parseAmount(json['score']),
    submissionLink: json['submissionLink'] as String?,
    submissionComment: json['submissionComment'] as String?,
  );

  Map<String, dynamic> toJson() => {
    'student': student.toJson(),
    'status': status,
    'score': score,
    'submissionLink': submissionLink,
    'submissionComment': submissionComment,
  };
}

/// `TaskDetailsResponse` of `GET /api/tasks/{id}` (and of every command on a
/// task: the backend answers with the updated task).
class TaskDetails {
  const TaskDetails({
    required this.taskId,
    required this.title,
    this.kind,
    this.description,
    this.courseId,
    this.subjectName,
    this.lessonId,
    this.deadline,
    this.requiresReview = false,
    this.maxScore,
    this.author,
    this.assignments = const [],
  });

  final int taskId;
  final TaskKind? kind;
  final String title;
  final String? description;
  final int? courseId;
  final String? subjectName;
  final int? lessonId;
  final DateTime? deadline;

  /// True when the work goes to the teacher (SUBMITTED) instead of being
  /// finished by the student.
  final bool requiresReview;
  final double? maxScore;
  final TaskPerson? author;
  final List<TaskAssignment> assignments;

  /// The assignment of [studentId], or null when he is not in the task.
  TaskAssignment? assignmentOf(int studentId) {
    for (final assignment in assignments) {
      if (assignment.student.id == studentId) return assignment;
    }
    return null;
  }

  factory TaskDetails.fromJson(Map<String, dynamic> json) {
    final rawAssignments = json['assignments'];
    return TaskDetails(
      taskId: (json['taskId'] as num?)?.toInt() ?? 0,
      kind: TaskKind.tryParse(json['kind'] as String?),
      title: json['title'] as String? ?? '',
      description: json['description'] as String?,
      courseId: (json['courseId'] as num?)?.toInt(),
      subjectName: json['subjectName'] as String?,
      lessonId: (json['lessonId'] as num?)?.toInt(),
      deadline: parseInstant(json['deadline']),
      requiresReview: json['requiresReview'] as bool? ?? false,
      maxScore: parseAmount(json['maxScore']),
      author: parsePerson(json['author']),
      assignments: rawAssignments is List
          ? rawAssignments
                .whereType<Map<String, dynamic>>()
                .map(TaskAssignment.fromJson)
                .toList(growable: false)
          : const <TaskAssignment>[],
    );
  }

  Map<String, dynamic> toJson() => {
    'taskId': taskId,
    'kind': kind?.code,
    'title': title,
    'description': description,
    'courseId': courseId,
    'subjectName': subjectName,
    'lessonId': lessonId,
    'deadline': deadline?.toUtc().toIso8601String(),
    'requiresReview': requiresReview,
    'maxScore': maxScore,
    'author': author?.toJson(),
    'assignments': [for (final a in assignments) a.toJson()],
  };
}
