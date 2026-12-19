import 'dart:async';

import 'package:flow_mobile/core/api/page_response.dart';
import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/auth/auth_state.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/features/tasks/data/models/authored_task.dart';
import 'package:flow_mobile/features/tasks/data/models/new_personal_task.dart';
import 'package:flow_mobile/features/tasks/data/models/student_task.dart';
import 'package:flow_mobile/features/tasks/data/models/submission.dart';
import 'package:flow_mobile/features/tasks/data/models/task_details.dart';
import 'package:flow_mobile/features/tasks/data/models/task_kind.dart';
import 'package:flow_mobile/features/tasks/data/models/task_person.dart';
import 'package:flow_mobile/features/tasks/data/tasks_api.dart';

const TaskPerson teacherAidar = TaskPerson(id: 10, fullName: 'Айдар Асакеев');

/// A student task with a long title (to check ellipsis on a 360 px phone).
StudentTask studentTask(
  int id, {
  TaskKind kind = TaskKind.teacher,
  String status = TaskStatus.todo,
  DateTime? deadline,
  double? score,
  double? maxScore,
  List<TaskPerson> assignees = const [],
}) => StudentTask(
  taskId: id,
  kind: kind,
  title: 'Задача $id с довольно длинным названием для узкого экрана телефона',
  subjectName: 'Базы данных',
  deadline: deadline ?? DateTime(2099, 12, 20, 18),
  status: status,
  score: score,
  maxScore: maxScore,
  author: teacherAidar,
  assignees: assignees,
);

/// The details of [task] as the backend answers: [mine] is the student with
/// the given id, the others are classmates.
TaskDetails detailsOf(
  StudentTask task, {
  required int studentId,
  List<TaskAssignment> classmates = const [],
}) => TaskDetails(
  taskId: task.taskId,
  kind: task.kind,
  title: task.title,
  description: 'Описание задачи ${task.taskId}',
  subjectName: task.subjectName,
  deadline: task.deadline,
  requiresReview: task.kind != TaskKind.personal,
  maxScore: task.maxScore,
  author: task.author,
  assignments: [
    TaskAssignment(
      student: TaskPerson(id: studentId, fullName: 'Тимур Асанов'),
      status: task.status,
      score: task.score,
    ),
    ...classmates,
  ],
);

/// Signed-in user without a network: replaces the real [AuthNotifier].
class FakeAuth extends AuthNotifier {
  FakeAuth(this._user);

  final User _user;

  @override
  AuthState build() => Authenticated(_user);
}

User userWithRole(UserRole role, {int id = 4}) =>
    User(id: id, email: 'user@flow.edu', fullName: 'Тимур Асанов', role: role);

/// TasksApi without HTTP: an in-memory backend.
///
/// * `*Error` is thrown by the call (after its gate, if any);
/// * `*Gate` holds the call until the completer completes;
/// * `*Calls` list what the screen asked for.
class FakeTasksApi implements TasksApi {
  FakeTasksApi({
    List<StudentTask>? mine,
    List<AuthoredTask>? authored,
    Map<int, TaskDetails>? detailsById,
    this.studentId = 4,
  }) : mine = mine ?? [],
       authored = authored ?? [],
       detailsById = detailsById ?? {};

  final int studentId;
  List<StudentTask> mine;
  List<AuthoredTask> authored;
  Map<int, TaskDetails> detailsById;

  Object? myError;
  Object? authoredError;
  Object? detailsError;
  Object? advanceError;
  Object? acceptError;
  Object? sendBackError;
  Object? scoreError;
  Object? createError;

  Completer<void>? myGate;
  Completer<void>? authoredGate;
  Completer<void>? detailsGate;
  Completer<void>? advanceGate;

  final List<({String? kind, bool? done, int page, int size})> myCalls = [];
  final List<int> authoredPages = [];
  final List<int> detailsCalls = [];
  final List<int> advanceCalls = [];

  /// What each [advance] call handed in (empty for the other steps).
  final List<Submission> submissions = [];
  final List<({int taskId, int studentId})> acceptCalls = [];
  final List<({int taskId, int studentId})> sendBackCalls = [];
  final List<({int taskId, int studentId, num score})> scoreCalls = [];
  final List<NewPersonalTask> created = [];

  @override
  Future<PageResponse<StudentTask>> myTasks({
    String? kind,
    bool? done,
    int page = 0,
    int size = TasksApi.pageSize,
  }) async {
    myCalls.add((kind: kind, done: done, page: page, size: size));
    if (myGate != null) await myGate!.future;
    if (myError != null) throw myError!;
    final source = [
      for (final task in mine)
        if ((kind == null || task.kind?.code == kind) &&
            (done == null || (task.status == TaskStatus.done) == done))
          task,
    ];
    return PageResponse(
      items: source.skip(page * size).take(size).toList(),
      page: page,
      size: size,
      total: source.length,
    );
  }

  @override
  Future<PageResponse<AuthoredTask>> authoredTasks({
    int page = 0,
    int size = TasksApi.pageSize,
  }) async {
    authoredPages.add(page);
    if (authoredGate != null) await authoredGate!.future;
    if (authoredError != null) throw authoredError!;
    return PageResponse(
      items: authored.skip(page * size).take(size).toList(),
      page: page,
      size: size,
      total: authored.length,
    );
  }

  /// The stored details of a task; for a task of [mine] they are made on demand.
  TaskDetails _current(int taskId) => detailsById[taskId] ??= detailsOf(
    mine.firstWhere((t) => t.taskId == taskId),
    studentId: studentId,
  );

  @override
  Future<TaskDetails> details(int taskId) async {
    detailsCalls.add(taskId);
    if (detailsGate != null) await detailsGate!.future;
    if (detailsError != null) throw detailsError!;
    return _current(taskId);
  }

  @override
  Future<TaskDetails> createPersonal(NewPersonalTask task) async {
    if (createError != null) throw createError!;
    created.add(task);
    final id = 1000 + created.length;
    final added = StudentTask(
      taskId: id,
      kind: TaskKind.personal,
      title: task.title,
      status: TaskStatus.todo,
      deadline: task.deadline,
    );
    mine = [added, ...mine];
    detailsById[id] = detailsOf(added, studentId: studentId);
    return detailsById[id]!;
  }

  @override
  Future<TaskDetails> advance(
    int taskId, {
    Submission submission = const Submission(),
  }) async {
    advanceCalls.add(taskId);
    submissions.add(submission);
    if (advanceGate != null) await advanceGate!.future;
    if (advanceError != null) throw advanceError!;
    final task = mine.firstWhere((t) => t.taskId == taskId);
    final next = switch (task.status) {
      TaskStatus.todo => TaskStatus.inProgress,
      TaskStatus.inProgress =>
        task.kind == TaskKind.personal ? TaskStatus.done : TaskStatus.submitted,
      _ => task.status,
    };
    return _setStudentStatus(taskId, next);
  }

  @override
  Future<TaskDetails> accept(int taskId, int studentId) async {
    acceptCalls.add((taskId: taskId, studentId: studentId));
    if (acceptError != null) throw acceptError!;
    return _setAssignment(taskId, studentId, status: TaskStatus.done);
  }

  @override
  Future<TaskDetails> sendBack(int taskId, int studentId) async {
    sendBackCalls.add((taskId: taskId, studentId: studentId));
    if (sendBackError != null) throw sendBackError!;
    return _setAssignment(taskId, studentId, status: TaskStatus.inProgress);
  }

  @override
  Future<TaskDetails> score(int taskId, int studentId, num score) async {
    scoreCalls.add((taskId: taskId, studentId: studentId, score: score));
    if (scoreError != null) throw scoreError!;
    return _setAssignment(taskId, studentId, score: score.toDouble());
  }

  TaskDetails _setStudentStatus(int taskId, String status) {
    mine = [
      for (final t in mine)
        if (t.taskId == taskId)
          StudentTask(
            taskId: t.taskId,
            kind: t.kind,
            title: t.title,
            subjectName: t.subjectName,
            deadline: t.deadline,
            status: status,
            score: t.score,
            maxScore: t.maxScore,
            author: t.author,
            assignees: t.assignees,
          )
        else
          t,
    ];
    return _setAssignment(taskId, studentId, status: status);
  }

  TaskDetails _setAssignment(
    int taskId,
    int studentId, {
    String? status,
    double? score,
  }) {
    final old = _current(taskId);
    detailsById[taskId] = TaskDetails(
      taskId: old.taskId,
      kind: old.kind,
      title: old.title,
      description: old.description,
      subjectName: old.subjectName,
      deadline: old.deadline,
      requiresReview: old.requiresReview,
      maxScore: old.maxScore,
      author: old.author,
      assignments: [
        for (final a in old.assignments)
          if (a.student.id == studentId)
            TaskAssignment(
              student: a.student,
              status: status ?? a.status,
              score: score ?? a.score,
            )
          else
            a,
      ],
    );
    return detailsById[taskId]!;
  }
}
