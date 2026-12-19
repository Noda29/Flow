import 'package:flow_mobile/features/tasks/data/models/authored_task.dart';
import 'package:flow_mobile/features/tasks/data/models/new_personal_task.dart';
import 'package:flow_mobile/features/tasks/data/models/student_task.dart';
import 'package:flow_mobile/features/tasks/data/models/submission.dart';
import 'package:flow_mobile/features/tasks/data/models/task_details.dart';
import 'package:flow_mobile/features/tasks/data/models/task_kind.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('Submission', () {
    test('should_trim_and_drop_empty_fields_when_built_from_input', () {
      final s = Submission.fromInput(' https://github.com/x/y ', '  ');

      expect(s.link, 'https://github.com/x/y');
      expect(s.comment, isNull);
      expect(s.toJson(), {'submissionLink': 'https://github.com/x/y'});
      expect(Submission.fromInput(' ', '').isEmpty, isTrue);
    });

    test('should_accept_only_web_links_when_checked', () {
      expect(isWebLink('https://github.com/x/y'), isTrue);
      expect(isWebLink('http://example.com'), isTrue);
      expect(isWebLink('javascript:alert(1)'), isFalse);
      expect(isWebLink('file:///etc/passwd'), isFalse);
      expect(isWebLink('github.com/x'), isFalse);
      expect(isWebLink('https://exa mple.com'), isFalse);
    });
  });

  group('TaskAssignment submission', () {
    test('should_read_the_link_and_comment_when_the_server_sends_them', () {
      final a = TaskAssignment.fromJson({
        'student': {'id': 4, 'fullName': 'Тимур'},
        'status': 'SUBMITTED',
        'submissionLink': 'https://github.com/timur/sql',
        'submissionComment': 'Готово',
      });

      expect(a.submissionLink, 'https://github.com/timur/sql');
      expect(a.submissionComment, 'Готово');
      expect(
        TaskAssignment.fromJson(a.toJson()).submissionLink,
        a.submissionLink,
      );
    });
  });

  group('StudentTask', () {
    test('should_parse_every_field_when_the_task_is_full', () {
      final task = StudentTask.fromJson({
        'taskId': 7,
        'kind': 'GROUP',
        'title': 'Групповой проект',
        'courseId': 3,
        'subjectName': 'ООП',
        'deadline': '2026-12-20T12:00:00Z',
        'overdue': true,
        'status': 'SUBMITTED',
        'score': 84.33,
        'maxScore': 100,
        'author': {'id': 10, 'fullName': 'Айдар Асакеев'},
        'assignees': [
          {'id': 4, 'fullName': 'Тимур Асанов'},
          {'id': 5, 'fullName': 'Айпери Токтогулова'},
        ],
      });

      expect(task.taskId, 7);
      expect(task.kind, TaskKind.group);
      expect(task.title, 'Групповой проект');
      expect(task.courseId, 3);
      expect(task.subjectName, 'ООП');
      expect(task.deadline, DateTime.utc(2026, 12, 20, 12).toLocal());
      expect(task.overdue, isTrue);
      expect(task.status, 'SUBMITTED');
      expect(task.score, 84.33);
      expect(task.maxScore, 100.0);
      expect(task.author?.fullName, 'Айдар Асакеев');
      expect(task.assignees.map((p) => p.id), [4, 5]);
    });

    test('should_use_defaults_when_optional_fields_are_missing', () {
      final task = StudentTask.fromJson({'taskId': 1});

      expect(task.title, '');
      expect(task.status, 'TODO');
      expect(task.kind, isNull);
      expect(task.deadline, isNull);
      expect(task.score, isNull);
      expect(task.author, isNull);
      expect(task.assignees, isEmpty);
      expect(task.overdue, isFalse);
    });

    test('should_keep_kind_null_when_server_sends_an_unknown_kind', () {
      final task = StudentTask.fromJson({'taskId': 1, 'kind': 'PROJECT'});

      expect(task.kind, isNull);
    });

    test('should_survive_a_round_trip_through_json', () {
      final original = StudentTask.fromJson({
        'taskId': 9,
        'kind': 'PERSONAL',
        'title': 'Сдать отчёт',
        'deadline': '2026-12-21T09:30:00Z',
        'status': 'IN_PROGRESS',
        'maxScore': 20,
        'author': {'id': 4, 'fullName': 'Тимур Асанов'},
      });

      final copy = StudentTask.fromJson(original.toJson());

      expect(copy.toJson(), original.toJson());
      expect(copy.deadline, original.deadline);
    });

    test('should_name_the_button_when_the_student_can_move_the_task', () {
      StudentTask of(String status, TaskKind kind) =>
          StudentTask(taskId: 1, title: 't', status: status, kind: kind);

      expect(of('TODO', TaskKind.teacher).advanceLabel, 'Взять в работу');
      expect(
        of('IN_PROGRESS', TaskKind.teacher).advanceLabel,
        'Сдать на проверку',
      );
      expect(
        of('IN_PROGRESS', TaskKind.group).advanceLabel,
        'Сдать на проверку',
      );
      expect(of('IN_PROGRESS', TaskKind.personal).advanceLabel, 'Завершить');
      expect(of('SUBMITTED', TaskKind.teacher).advanceLabel, isNull);
      expect(of('DONE', TaskKind.personal).advanceLabel, isNull);
    });

    test('should_confirm_each_status_change_when_the_button_worked', () {
      expect(
        advanceSuccessMessage('TODO', TaskKind.teacher),
        'Задача взята в работу',
      );
      expect(
        advanceSuccessMessage('IN_PROGRESS', TaskKind.personal),
        'Задача завершена',
      );
      expect(
        advanceSuccessMessage('IN_PROGRESS', TaskKind.group),
        'Задача сдана на проверку',
      );
    });
  });

  group('AuthoredTask', () {
    test('should_parse_progress_counters_when_the_task_is_loaded', () {
      final task = AuthoredTask.fromJson({
        'taskId': 5,
        'kind': 'TEACHER',
        'title': 'SQL-запросы',
        'subjectName': 'Базы данных',
        'deadline': '2026-12-21T00:00:00Z',
        'assigned': 4,
        'submitted': 2,
        'done': 1,
      });

      expect(task.taskId, 5);
      expect(task.kind, TaskKind.teacher);
      expect(task.assigned, 4);
      expect(task.submitted, 2);
      expect(task.done, 1);
      expect(task.doneCapped, 1);
    });

    test('should_cap_done_at_assigned_when_the_count_is_broken', () {
      final task = AuthoredTask.fromJson({
        'taskId': 5,
        'assigned': 5,
        'done': 17,
      });

      expect(task.doneCapped, 5);
    });
  });

  group('TaskDetails', () {
    final json = {
      'taskId': 5,
      'kind': 'TEACHER',
      'title': 'SQL-запросы',
      'description': 'Решить пять задач',
      'subjectName': 'Базы данных',
      'lessonId': 12,
      'deadline': '2026-12-21T00:00:00Z',
      'requiresReview': true,
      'maxScore': 100,
      'author': {'id': 10, 'fullName': 'Айдар Асакеев'},
      'assignments': [
        {
          'student': {'id': 4, 'fullName': 'Тимур Асанов'},
          'status': 'DONE',
          'score': 87.5,
        },
        {
          'student': {'id': 5, 'fullName': 'Айпери Токтогулова'},
          'status': 'SUBMITTED',
        },
      ],
    };

    test('should_parse_the_task_with_its_assignments', () {
      final task = TaskDetails.fromJson(json);

      expect(task.description, 'Решить пять задач');
      expect(task.lessonId, 12);
      expect(task.requiresReview, isTrue);
      expect(task.maxScore, 100.0);
      expect(task.assignments, hasLength(2));
      expect(task.assignments.first.score, 87.5);
      expect(task.assignments.last.score, isNull);
    });

    test('should_find_the_assignment_when_the_student_is_in_the_task', () {
      final task = TaskDetails.fromJson(json);

      expect(task.assignmentOf(5)?.status, 'SUBMITTED');
      expect(task.assignmentOf(99), isNull);
    });

    test('should_have_no_assignments_when_the_list_is_missing', () {
      final task = TaskDetails.fromJson({'taskId': 1, 'title': 't'});

      expect(task.assignments, isEmpty);
      expect(task.requiresReview, isFalse);
    });

    test('should_survive_a_round_trip_through_json', () {
      final task = TaskDetails.fromJson(json);

      expect(TaskDetails.fromJson(task.toJson()).toJson(), task.toJson());
    });
  });

  group('NewPersonalTask', () {
    test('should_send_only_the_title_when_nothing_else_is_set', () {
      const task = NewPersonalTask(title: 'Купить учебник');

      expect(task.toJson(), {'title': 'Купить учебник'});
    });

    test('should_send_the_deadline_as_a_utc_instant_when_it_is_set', () {
      final task = NewPersonalTask(
        title: 'Курсовая',
        description: 'Глава 2',
        deadline: DateTime.utc(2026, 12, 25, 18),
      );

      expect(task.toJson(), {
        'title': 'Курсовая',
        'description': 'Глава 2',
        'deadline': '2026-12-25T18:00:00.000Z',
      });
    });
  });
}
