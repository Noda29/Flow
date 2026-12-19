import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import '../../../core/api/page_response.dart';
import 'models/authored_task.dart';
import 'models/new_personal_task.dart';
import 'models/student_task.dart';
import 'models/submission.dart';
import 'models/task_details.dart';

/// Tasks of the current user. Contract: frontend/src/api/generated/tasks/tasks.ts
/// and backend `app.flow.tasks.api.TaskController`.
///
/// Every command answers with the updated task; who may do what is decided
/// by the backend (a wrong call comes back as an [ApiException]).
class TasksApi {
  const TasksApi(this._client);

  final ApiClient _client;

  /// Page size of the lists (server allows 1..100, default 20).
  static const int pageSize = 20;

  /// `GET /api/tasks/my?kind&done&page&size` (student): the nearest deadline
  /// first. [done] true = finished, false = not finished, null = all.
  Future<PageResponse<StudentTask>> myTasks({
    String? kind,
    bool? done,
    int page = 0,
    int size = pageSize,
  }) async => PageResponse.fromJson(
    _map(
      await _client.get(
        '/api/tasks/my',
        query: {'kind': ?kind, 'done': ?done, 'page': page, 'size': size},
      ),
    ),
    StudentTask.fromJson,
  );

  /// `GET /api/tasks/authored?page&size` (teacher): own tasks with progress.
  Future<PageResponse<AuthoredTask>> authoredTasks({
    int page = 0,
    int size = pageSize,
  }) async => PageResponse.fromJson(
    _map(
      await _client.get(
        '/api/tasks/authored',
        query: {'page': page, 'size': size},
      ),
    ),
    AuthoredTask.fromJson,
  );

  /// `GET /api/tasks/{taskId}`: for the author or an assignee only.
  Future<TaskDetails> details(int taskId) async =>
      TaskDetails.fromJson(_map(await _client.get('/api/tasks/$taskId')));

  /// `POST /api/tasks/personal` (student).
  Future<TaskDetails> createPersonal(NewPersonalTask task) async =>
      TaskDetails.fromJson(
        _map(await _client.post('/api/tasks/personal', body: task.toJson())),
      );

  /// `POST /api/tasks/{taskId}/advance` (student): take into work, then hand in
  /// (a personal task: finish). A [submission] (link, comment) may go only
  /// with handing in; an empty one sends no body.
  Future<TaskDetails> advance(
    int taskId, {
    Submission submission = const Submission(),
  }) async => TaskDetails.fromJson(
    _map(
      await _client.post(
        '/api/tasks/$taskId/advance',
        body: submission.isEmpty ? null : submission.toJson(),
      ),
    ),
  );

  /// `POST /api/tasks/{taskId}/assignments/{studentId}/accept` (author).
  Future<TaskDetails> accept(int taskId, int studentId) async =>
      TaskDetails.fromJson(
        _map(
          await _client.post(
            '/api/tasks/$taskId/assignments/$studentId/accept',
          ),
        ),
      );

  /// `POST /api/tasks/{taskId}/assignments/{studentId}/send-back` (author).
  Future<TaskDetails> sendBack(int taskId, int studentId) async =>
      TaskDetails.fromJson(
        _map(
          await _client.post(
            '/api/tasks/$taskId/assignments/$studentId/send-back',
          ),
        ),
      );

  /// `PUT /api/tasks/{taskId}/assignments/{studentId}/score` (author): grades
  /// an accepted work; a second call corrects the score.
  Future<TaskDetails> score(int taskId, int studentId, num score) async =>
      TaskDetails.fromJson(
        _map(
          await _client.put(
            '/api/tasks/$taskId/assignments/$studentId/score',
            body: {'score': score},
          ),
        ),
      );

  static Map<String, dynamic> _map(Object? json) {
    if (json is Map<String, dynamic>) return json;
    throw const ApiException(message: 'Некорректный ответ сервера');
  }
}

final tasksApiProvider = Provider<TasksApi>(
  (ref) => TasksApi(ref.watch(apiClientProvider)),
);
