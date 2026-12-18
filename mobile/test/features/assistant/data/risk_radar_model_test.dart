import 'package:flow_mobile/features/assistant/data/models/risk.dart';
import 'package:flow_mobile/features/assistant/data/models/risk_radar.dart';
import 'package:flow_mobile/features/assistant/data/models/study_plan.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('reasons', () {
    test('should_parse_reasons_when_risk_and_plan_entry_have_them', () {
      final risk = Risk.fromJson({
        'assignmentId': 1,
        'reasons': ['До дедлайна менее 24 ч', 5, 'Посещаемость 62% за 30 дней'],
      });
      final entry = PlanEntry.fromJson({
        'assignmentId': 1,
        'reasons': ['3 прогула за 2 недели'],
      });

      // Non-string items are dropped instead of crashing the screen.
      expect(risk.reasons, [
        'До дедлайна менее 24 ч',
        'Посещаемость 62% за 30 дней',
      ]);
      expect(entry.reasons, ['3 прогула за 2 недели']);
      expect(Risk.fromJson(risk.toJson()).reasons, risk.reasons);
    });

    test('should_default_to_empty_when_reasons_missing_or_not_a_list', () {
      expect(Risk.fromJson({}).reasons, isEmpty);
      expect(PlanEntry.fromJson({'reasons': 'нет'}).reasons, isEmpty);
    });
  });

  group('RiskRadar', () {
    const json = {
      'summary': {
        'totalStudents': 2,
        'criticalCount': 1,
        'attentionCount': 0,
        'okCount': 1,
      },
      'students': [
        {
          'studentId': 11,
          'fullName': 'Бека Асанов',
          'email': 'beka@flow.kg',
          'groupCode': 'D-23-2',
          'highRiskTasksCount': 2,
          'maxRiskProbability': 0.914,
          'attendancePercent': 55,
          'tuitionDebt': 30000,
          'currency': 'KGS',
          'riskStatus': 'CRITICAL',
          'factors': ['2 задачи с высоким риском', 'Посещаемость 55%'],
        },
        {
          'studentId': 12,
          'fullName': 'Вика Ли',
          'attendancePercent': null,
          'riskStatus': 'SOMETHING_NEW',
        },
      ],
    };

    test('should_parse_summary_and_students_when_json_is_complete', () {
      final radar = RiskRadar.fromJson(json);

      expect(radar.summary.totalStudents, 2);
      expect(radar.summary.countOf(RadarStatus.critical), 1);
      final beka = radar.students.first;
      expect(beka.studentId, 11);
      expect(beka.groupCode, 'D-23-2');
      expect(beka.highRiskTasksCount, 2);
      expect(beka.riskPercent, 91);
      expect(beka.attendancePercent, 55);
      expect(beka.tuitionDebt, 30000);
      expect(beka.hasDebt, isTrue);
      expect(beka.status, RadarStatus.critical);
      expect(beka.factors, hasLength(2));
      expect(
        RiskRadar.fromJson(radar.toJson()).students.first.factors,
        beka.factors,
      );
    });

    test('should_use_safe_defaults_when_fields_missing_or_unknown', () {
      final vika = RiskRadar.fromJson(json).students.last;

      expect(vika.attendancePercent, isNull);
      expect(vika.status, RadarStatus.ok);
      expect(vika.hasDebt, isFalse);
      expect(vika.factors, isEmpty);
      expect(RiskRadar.fromJson({}).students, isEmpty);
    });

    test('should_keep_only_chosen_status_when_filtered', () {
      final radar = RiskRadar.fromJson(json);

      expect(radar.filtered(null), hasLength(2));
      expect(radar.filtered(RadarStatus.critical).map((s) => s.studentId), [
        11,
      ]);
      expect(radar.filtered(RadarStatus.attention), isEmpty);
    });

    test('should_clamp_probability_and_guard_non_finite_debt', () {
      RadarStudent studentWith({double prob = 0, double debt = 0}) =>
          RadarStudent(
            studentId: 1,
            fullName: 'Тест',
            email: 't@flow.kg',
            status: RadarStatus.ok,
            maxRiskProbability: prob,
            tuitionDebt: debt,
          );

      expect(studentWith(prob: double.nan).riskPercent, 0);
      expect(studentWith(prob: double.infinity).riskPercent, 100);
      expect(studentWith(prob: double.negativeInfinity).riskPercent, 0);
      expect(studentWith(prob: 1.5).riskPercent, 100);
      expect(studentWith(prob: -0.2).riskPercent, 0);

      expect(studentWith(debt: double.infinity).hasDebt, isFalse);
      expect(studentWith(debt: double.nan).hasDebt, isFalse);
      expect(studentWith(debt: double.negativeInfinity).hasDebt, isFalse);
      expect(studentWith(debt: -100).hasDebt, isFalse);
      expect(studentWith(debt: 0).hasDebt, isFalse);
      expect(studentWith(debt: 0.01).hasDebt, isTrue);
    });
  });
}
