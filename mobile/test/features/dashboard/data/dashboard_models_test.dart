import 'package:flow_mobile/features/dashboard/data/models/dashboard.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('should_parse_every_block_when_student_dashboard_is_full', () {
    final d = Dashboard.fromJson({
      'fullName': 'Бегайым Кенешбекова',
      'role': 'STUDENT',
      'sections': ['SCHEDULE', 'MY_TASKS', 'RISKS', 42],
      'todaySchedule': [
        {
          'startsAt': '2026-12-17T04:00:00Z',
          'endsAt': '2026-12-17T05:30:00Z',
          'subjectName': 'Базы данных',
          'type': 'LECTURE',
          'roomCode': '209',
        },
      ],
      'myTasks': [
        {
          'taskId': 7,
          'title': 'ER-диаграмма',
          'status': 'IN_PROGRESS',
          'author': 'Айдар Асакеев',
          'deadline': '2026-12-20T18:00:00Z',
        },
      ],
      'chats': [
        {'chatId': 3, 'title': 'D-23-2'},
      ],
      'upcoming': [
        {'itemType': 'EVENT', 'title': 'Субботник', 'subtype': 'COLLEGE'},
      ],
      'monthProgress': {'month': '2026-12', 'done': 3, 'total': 4},
      'highRiskTasks': 2,
      'unreadNotifications': 5,
    });

    expect(d.firstName, 'Бегайым');
    expect(d.has('SCHEDULE'), isTrue);
    expect(d.has('CHATS'), isFalse);
    expect(d.sections, hasLength(3));
    expect(d.todaySchedule.single.subjectName, 'Базы данных');
    expect(d.todaySchedule.single.startsAt!.isUtc, isFalse);
    expect(d.myTasks.single.taskId, 7);
    expect(d.myTasks.single.author, 'Айдар Асакеев');
    expect(d.chats.single.lastMessage, isNull);
    expect(d.upcoming.single.subtype, 'COLLEGE');
    expect(d.monthProgress!.percent, 75);
    expect(d.highRiskTasks, 2);
    expect(d.unreadNotifications, 5);
  });

  test('should_use_defaults_when_fields_are_missing', () {
    final d = Dashboard.fromJson({});

    expect(d.fullName, '');
    expect(d.firstName, '');
    expect(d.sections, isEmpty);
    expect(d.todaySchedule, isEmpty);
    expect(d.monthProgress, isNull);
    expect(d.highRiskTasks, 0);
  });

  test('should_never_show_more_done_than_total_when_server_sends_17_of_5', () {
    final progress = DashboardProgress.fromJson({
      'month': '2026-12',
      'done': 17,
      'total': 5,
      'percent': 340,
    });
    final authored = DashboardAuthoredTask.fromJson({
      'taskId': 1,
      'title': 'Лабораторная 3',
      'assigned': 5,
      'done': 17,
    });

    expect(progress.safeDone, 5);
    expect(progress.percent, 100);
    expect(authored.safeDone, 5);
  });

  test('should_keep_values_when_converted_to_json_and_back', () {
    final original = Dashboard.fromJson({
      'fullName': 'Айдар Асакеев',
      'role': 'TEACHER',
      'sections': ['AUTHORED_TASKS'],
      'authoredTasks': [
        {
          'taskId': 9,
          'title': 'Курсовая',
          'subjectName': 'ООП',
          'assigned': 20,
          'done': 12,
        },
      ],
    });
    final copy = Dashboard.fromJson(original.toJson());

    expect(copy.role, 'TEACHER');
    expect(copy.authoredTasks.single.title, 'Курсовая');
    expect(copy.authoredTasks.single.done, 12);
  });
}
