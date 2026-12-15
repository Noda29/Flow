import 'package:flow_mobile/features/assistant/data/models/risk.dart';
import 'package:flutter_test/flutter_test.dart';

Risk _withProbability(double p) => Risk(
  assignmentId: 1,
  taskId: 1,
  title: 'Задача',
  probability: p,
  level: RiskLevel.low,
);

void main() {
  test('should_map_edges_to_0_and_100_when_probability_is_0_or_1', () {
    expect(_withProbability(0).percent, 0);
    expect(_withProbability(1).percent, 100);
    expect(_withProbability(0.005).percent, 1);
    expect(_withProbability(0.994).percent, 99);
  });

  test('should_clamp_when_probability_is_out_of_range', () {
    expect(_withProbability(-0.3).percent, 0);
    expect(_withProbability(1.7).percent, 100);
    expect(_withProbability(double.negativeInfinity).percent, 0);
    expect(_withProbability(double.infinity).percent, 100);
  });

  test('should_be_zero_not_throw_when_probability_is_nan', () {
    expect(_withProbability(double.nan).percent, 0);
  });
}
