import 'package:flow_mobile/features/assistant/data/models/assistant_command.dart';
import 'package:flow_mobile/features/assistant/data/models/risk.dart';
import 'package:flow_mobile/features/assistant/data/models/study_plan.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('Risk', () {
    test('should_parse_all_fields_when_json_is_complete', () {
      final risk = Risk.fromJson({
        'assignmentId': 11,
        'taskId': 5,
        'title': 'Курсовая',
        'deadline': '2030-01-01T10:00:00Z',
        'probability': 0.834,
        'level': 'HIGH',
        'scorer': 'ONNX',
        'scoredAt': '2029-12-30T08:00:00Z',
      });

      expect(risk.assignmentId, 11);
      expect(risk.taskId, 5);
      expect(risk.title, 'Курсовая');
      expect(risk.probability, closeTo(0.834, 1e-9));
      expect(risk.percent, 83);
      expect(risk.level, RiskLevel.high);
      expect(risk.scorer, RiskScorer.onnx);
      expect(risk.deadline, DateTime.utc(2030, 1, 1, 10).toLocal());
      expect(risk.deadline!.isUtc, isFalse);
      expect(risk.scoredAt, DateTime.utc(2029, 12, 30, 8).toLocal());
    });

    test('should_use_defaults_when_fields_are_missing_or_unknown', () {
      final risk = Risk.fromJson({'probability': 1, 'level': 'EXTREME'});

      expect(risk.title, '');
      expect(risk.probability, 1.0);
      expect(risk.percent, 100);
      expect(risk.level, RiskLevel.low);
      expect(risk.deadline, isNull);
      expect(risk.scorer, isNull);
    });

    test('should_round_trip_when_serialized_to_json', () {
      final json = {
        'assignmentId': 1,
        'taskId': 2,
        'title': 'Лаба',
        'deadline': '2030-01-01T10:00:00.000Z',
        'probability': 0.5,
        'level': 'MEDIUM',
        'scorer': 'RULE_BASED',
        'scoredAt': null,
        'reasons': <String>['Задача ещё не взята в работу'],
      };

      expect(Risk.fromJson(json).toJson(), json);
    });
  });

  group('StudyPlan', () {
    test('should_parse_days_and_unplanned_when_plan_is_returned', () {
      final plan = StudyPlan.fromJson({
        'mode': 'EARLIEST_DEADLINE',
        'days': [
          {
            'day': '2030-01-02',
            'entries': [
              {
                'assignmentId': 1,
                'taskId': 7,
                'title': 'Диплом',
                'deadline': '2030-01-02T18:00:00Z',
                'risk': 'HIGH',
                'fitsBeforeDeadline': false,
              },
            ],
          },
          {'day': '2030-01-03', 'entries': <Object>[]},
        ],
        'unplanned': [
          {'assignmentId': 2, 'title': 'Реферат', 'risk': 'LOW'},
        ],
      });

      expect(plan.mode, PlanMode.earliestDeadline);
      expect(plan.days, hasLength(2));
      expect(plan.busyDays, hasLength(1));
      expect(plan.days.first.day, DateTime(2030, 1, 2));
      final entry = plan.days.first.entries.single;
      expect(entry.title, 'Диплом');
      expect(entry.risk, RiskLevel.high);
      expect(entry.fitsBeforeDeadline, isFalse);
      expect(plan.unplanned.single.title, 'Реферат');
      expect(plan.unplanned.single.fitsBeforeDeadline, isTrue);
      expect(plan.isEmpty, isFalse);
      expect(plan.toJson()['days'], [
        {
          'day': '2030-01-02',
          'entries': [entry.toJson()],
        },
        {'day': '2030-01-03', 'entries': <Object>[]},
      ]);
    });

    test('should_be_empty_when_all_days_have_no_entries', () {
      final plan = StudyPlan.fromJson({
        'days': [
          {'day': '2030-01-02', 'entries': <Object>[]},
        ],
      });

      expect(plan.mode, PlanMode.highestRisk);
      expect(plan.unplanned, isEmpty);
      expect(plan.isEmpty, isTrue);
    });
  });

  group('PlanParams', () {
    test('should_use_server_defaults_when_created_without_arguments', () {
      const params = PlanParams();

      expect(params.toQuery(), {
        'mode': 'HIGHEST_RISK',
        'days': 7,
        'perDay': 2,
      });
    });

    test('should_send_text_values_when_used_as_action_params', () {
      final params = const PlanParams().copyWith(
        mode: PlanMode.earliestDeadline,
        days: 14,
        perDay: 3,
      );

      expect(params.toActionParams(), {
        'mode': 'EARLIEST_DEADLINE',
        'days': '14',
        'perDay': '3',
      });
      expect(
        params,
        const PlanParams(mode: PlanMode.earliestDeadline, days: 14, perDay: 3),
      );
    });
  });

  group('AssistantReply', () {
    test('should_parse_message_and_items_when_command_answers', () {
      final reply = AssistantReply.fromJson({
        'actionId': 'show-risks',
        'message': 'Задач с высоким риском: 1 из 2',
        'items': [
          {'title': 'Курсовая', 'detail': 'Срок: 01.01 10:00', 'tag': 'HIGH'},
          {'title': 'Лаба'},
        ],
      });

      expect(reply.actionId, 'show-risks');
      expect(reply.message, 'Задач с высоким риском: 1 из 2');
      expect(reply.items, hasLength(2));
      expect(reply.items.first.tag, 'HIGH');
      expect(reply.items.last.detail, isNull);
      expect(AssistantReply.fromJson(reply.toJson()).items, hasLength(2));
    });

    test('should_have_no_items_when_items_are_missing', () {
      final reply = AssistantReply.fromJson({
        'actionId': 'recalculate-risks',
        'message': 'Оценка обновлена, задач: 3',
      });

      expect(reply.items, isEmpty);
    });
  });

  test('should_parse_command_when_actions_are_listed', () {
    final command = AssistantCommand.fromJson({
      'id': 'make-plan',
      'title': 'Составить план',
      'description': 'Раскладывает задачи по дням',
    });

    expect(command.id, 'make-plan');
    expect(command.title, 'Составить план');
    expect(command.toJson()['description'], 'Раскладывает задачи по дням');
  });
}
