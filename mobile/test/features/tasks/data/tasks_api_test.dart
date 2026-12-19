import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flow_mobile/core/api/api_client.dart';
import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flow_mobile/features/tasks/data/models/submission.dart';
import 'package:flow_mobile/features/tasks/data/models/new_personal_task.dart';
import 'package:flow_mobile/features/tasks/data/tasks_api.dart';
import 'package:flutter_test/flutter_test.dart';

/// Answers every request with [body] and remembers the request (no network).
class _StubAdapter implements HttpClientAdapter {
  _StubAdapter(this.body);

  final Object body;
  RequestOptions? last;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    last = options;
    return ResponseBody.fromString(
      jsonEncode(body),
      200,
      headers: {
        Headers.contentTypeHeader: ['application/json'],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

const Map<String, Object?> _details = {
  'taskId': 5,
  'title': 'SQL-запросы',
  'kind': 'TEACHER',
  'assignments': [],
};

void main() {
  TasksApi apiWith(_StubAdapter adapter) {
    final dio = Dio(BaseOptions(baseUrl: 'https://api.test'))
      ..httpClientAdapter = adapter;
    return TasksApi(
      ApiClient(tokenStorage: InMemoryTokenStorage('jwt'), dio: dio),
    );
  }

  test(
    'should_get_my_tasks_with_filter_and_paging_when_list_is_requested',
    () async {
      final adapter = _StubAdapter({
        'items': [
          {'taskId': 1, 'title': 'Отчёт', 'status': 'TODO', 'kind': 'PERSONAL'},
        ],
        'page': 0,
        'size': 20,
        'total': 1,
      });

      final page = await apiWith(adapter)
          .myTasks(kind: 'PERSONAL', done: false, page: 0);

      expect(adapter.last?.method, 'GET');
      expect(adapter.last?.path, '/api/tasks/my');
      expect(adapter.last?.queryParameters, {
        'kind': 'PERSONAL',
        'done': false,
        'page': 0,
        'size': 20,
      });
      expect(page.items.single.title, 'Отчёт');
      expect(page.total, 1);
    },
  );

  test('should_leave_out_kind_and_done_when_no_filter_is_chosen', () async {
    final adapter = _StubAdapter({
      'items': [],
      'page': 2,
      'size': 20,
      'total': 0,
    });

    await apiWith(adapter).myTasks(page: 2);

    expect(adapter.last?.queryParameters, {'page': 2, 'size': 20});
  });

  test('should_get_authored_tasks_when_teacher_list_is_requested', () async {
    final adapter = _StubAdapter({
      'items': [
        {'taskId': 5, 'title': 'SQL', 'assigned': 4, 'submitted': 2, 'done': 1},
      ],
      'page': 0,
      'size': 20,
      'total': 1,
    });

    final page = await apiWith(adapter).authoredTasks();

    expect(adapter.last?.path, '/api/tasks/authored');
    expect(page.items.single.submitted, 2);
  });

  test('should_get_one_task_when_details_are_requested', () async {
    final adapter = _StubAdapter(_details);

    final task = await apiWith(adapter).details(5);

    expect(adapter.last?.method, 'GET');
    expect(adapter.last?.path, '/api/tasks/5');
    expect(task.title, 'SQL-запросы');
  });

  test('should_post_the_new_personal_task_when_it_is_created', () async {
    final adapter = _StubAdapter(_details);

    await apiWith(adapter).createPersonal(
      NewPersonalTask(
        title: 'Курсовая',
        deadline: DateTime.utc(2026, 12, 25, 18),
      ),
    );

    expect(adapter.last?.method, 'POST');
    expect(adapter.last?.path, '/api/tasks/personal');
    expect(adapter.last?.data, {
      'title': 'Курсовая',
      'deadline': '2026-12-25T18:00:00.000Z',
    });
  });

  test('should_post_advance_when_the_student_moves_a_task', () async {
    final adapter = _StubAdapter(_details);

    await apiWith(adapter).advance(5);

    expect(adapter.last?.method, 'POST');
    expect(adapter.last?.path, '/api/tasks/5/advance');
    expect(adapter.last?.data, isNull);
  });

  test('should_send_the_submission_as_body_when_handing_in', () async {
    final adapter = _StubAdapter(_details);

    await apiWith(adapter).advance(
      5,
      submission: const Submission(
        link: 'https://github.com/timur/sql',
        comment: 'Готово',
      ),
    );

    expect(adapter.last?.data, {
      'submissionLink': 'https://github.com/timur/sql',
      'submissionComment': 'Готово',
    });
  });

  test('should_post_accept_and_send_back_for_one_student', () async {
    final adapter = _StubAdapter(_details);
    final api = apiWith(adapter);

    await api.accept(5, 4);
    expect(adapter.last?.method, 'POST');
    expect(adapter.last?.path, '/api/tasks/5/assignments/4/accept');

    await api.sendBack(5, 4);
    expect(adapter.last?.method, 'POST');
    expect(adapter.last?.path, '/api/tasks/5/assignments/4/send-back');
  });

  test('should_put_the_score_when_a_work_is_graded', () async {
    final adapter = _StubAdapter(_details);

    await apiWith(adapter).score(5, 4, 87.5);

    expect(adapter.last?.method, 'PUT');
    expect(adapter.last?.path, '/api/tasks/5/assignments/4/score');
    expect(adapter.last?.data, {'score': 87.5});
  });

  test('should_throw_api_exception_when_the_answer_is_not_an_object', () async {
    final adapter = _StubAdapter(['unexpected']);

    expect(
      apiWith(adapter).details(5),
      throwsA(
        isA<ApiException>().having(
          (e) => e.message,
          'message',
          'Некорректный ответ сервера',
        ),
      ),
    );
  });
}
