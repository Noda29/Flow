import 'dart:math' as math;

import 'package:fl_chart/fl_chart.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../data/models/progress_models.dart';

// Date formats are created once, on first use: top-level finals are lazy in
// Dart, so they pick up the `ru` locale that main.dart (or a test's setUpAll)
// sets before any screen is built.
final DateFormat _monthFormat = DateFormat('LLLL');
final DateFormat _weekdayFormat = DateFormat('EEE');
final DateFormat _dayMonthFormat = DateFormat('dd.MM');

/// Upper bound of a count axis: at least 4 and divisible by 4, so the axis
/// always has 4 whole steps and never a zero range (all-zero data is fine).
int niceAxisMax(int maxValue) => maxValue <= 4 ? 4 : ((maxValue + 3) ~/ 4) * 4;

TextStyle? _axisStyle(BuildContext context) =>
    Theme.of(context).textTheme.bodySmall
        ?.copyWith(fontSize: 11, color: AppColors.mutedForeground);

FlTitlesData _titles({
  required BuildContext context,
  required double leftInterval,
  required double bottomInterval,
  required String? Function(int index) bottomLabel,
}) {
  final style = _axisStyle(context);
  const hidden = AxisTitles(sideTitles: SideTitles(showTitles: false));
  return FlTitlesData(
    topTitles: hidden,
    rightTitles: hidden,
    leftTitles: AxisTitles(
      sideTitles: SideTitles(
        showTitles: true,
        reservedSize: 28,
        interval: leftInterval,
        getTitlesWidget: (value, meta) => SideTitleWidget(
          meta: meta,
          child: Text('${value.toInt()}', style: style),
        ),
      ),
    ),
    bottomTitles: AxisTitles(
      sideTitles: SideTitles(
        showTitles: true,
        reservedSize: 26,
        interval: bottomInterval,
        getTitlesWidget: (value, meta) {
          final label = value == value.roundToDouble()
              ? bottomLabel(value.toInt())
              : null;
          if (label == null) return const SizedBox.shrink();
          return SideTitleWidget(
            meta: meta,
            child: Text(label, style: style),
          );
        },
      ),
    ),
  );
}

FlGridData _grid(double interval) => FlGridData(
  drawVerticalLine: false,
  horizontalInterval: interval,
  getDrawingHorizontalLine: (_) =>
      const FlLine(color: AppColors.border, strokeWidth: 1),
);

/// «Мой прогресс»: share of done tasks as a ring with the percent inside.
class MonthRing extends StatelessWidget {
  const MonthRing(this.progress, {super.key});

  static const Key chartKey = Key('progress.monthRing');

  final MonthProgress progress;

  /// Sections of the ring. Zero-value sections are left out (fl_chart would
  /// divide by a zero sum); with nothing due the ring is one soft circle.
  static List<PieChartSectionData> sections(ProgressSummary s) {
    PieChartSectionData section(double value, Color color) =>
        PieChartSectionData(
          value: value,
          color: color,
          radius: 14,
          showTitle: false,
        );
    if (s.total == 0) return [section(1, AppColors.primarySoft)];
    return [
      if (s.done > 0) section(s.done.toDouble(), AppColors.primary),
      if (s.total > s.done)
        section((s.total - s.done).toDouble(), AppColors.primarySoft),
    ];
  }

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final s = progress.summary;
    final start = progress.monthStart;
    final monthName = start == null ? 'месяц' : _monthFormat.format(start);

    return Semantics(
      label: 'Выполнено ${s.done} из ${s.total}, ${s.percent}%',
      child: Row(
        children: [
          SizedBox.square(
            dimension: 120,
            child: Stack(
              alignment: Alignment.center,
              children: [
                PieChart(
                  key: chartKey,
                  PieChartData(
                    sections: sections(s),
                    startDegreeOffset: -90,
                    sectionsSpace: 0,
                    centerSpaceRadius: 44,
                    pieTouchData: PieTouchData(enabled: false),
                  ),
                ),
                Text(
                  '${s.percent}%',
                  style: text.headlineSmall?.copyWith(
                    fontWeight: FontWeight.w800,
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(width: 16),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('${s.done} из ${s.total}', style: text.titleLarge),
                Text('задач выполнено за $monthName', style: text.bodySmall),
                const SizedBox(height: 6),
                Text(
                  s.total == 0
                      ? 'Задач с дедлайном в этом месяце нет'
                      : 'Осталось: ${s.total - s.done}',
                  style: text.labelMedium?.copyWith(color: AppColors.primary),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// «Статистика недели»: deadlines per day, Mon..Sun.
class WeekLoadChart extends StatelessWidget {
  const WeekLoadChart(this.week, {super.key});

  static const Key chartKey = Key('progress.weekChart');

  final WeekLoad week;

  @override
  Widget build(BuildContext context) {
    final days = week.chartDays;
    final maxDue = days.fold<int>(0, (m, d) => math.max(m, d.due));
    final maxY = niceAxisMax(maxDue);
    final interval = (maxY / 4).toDouble();

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Semantics(
          label: [
            for (final d in days) '${_weekdayFormat.format(d.day!)}: ${d.due}',
          ].join(', '),
          child: SizedBox(
            height: 190,
            child: BarChart(
              key: chartKey,
              BarChartData(
                minY: 0,
                maxY: maxY.toDouble(),
                alignment: BarChartAlignment.spaceAround,
                barTouchData: const BarTouchData(enabled: false),
                borderData: FlBorderData(show: false),
                gridData: _grid(interval),
                titlesData: _titles(
                  context: context,
                  leftInterval: interval,
                  bottomInterval: 1,
                  bottomLabel: (i) => i >= 0 && i < days.length
                      ? _weekdayFormat.format(days[i].day!)
                      : null,
                ),
                barGroups: [
                  for (final (i, d) in days.indexed)
                    BarChartGroupData(
                      x: i,
                      barRods: [
                        BarChartRodData(
                          toY: d.due.toDouble(),
                          color: AppColors.primary,
                          width: 16,
                          borderRadius: BorderRadius.circular(6),
                          backDrawRodData: BackgroundBarChartRodData(
                            show: true,
                            toY: maxY.toDouble(),
                            color: AppColors.primarySoft,
                          ),
                        ),
                      ],
                    ),
                ],
              ),
            ),
          ),
        ),
        if (maxDue == 0) ...[
          const SizedBox(height: 8),
          Text(
            'На этой неделе дедлайнов нет',
            style: Theme.of(context).textTheme.bodySmall,
            textAlign: TextAlign.center,
          ),
        ],
      ],
    );
  }
}

/// «Сдано вовремя по неделям»: deadlines vs. on-time work, one point a week.
class TrendChart extends StatelessWidget {
  const TrendChart(this.weeks, {super.key});

  static const Key chartKey = Key('progress.trendChart');

  final List<WeekTrend> weeks;

  @override
  Widget build(BuildContext context) {
    final n = weeks.length;
    final maxY = niceAxisMax(
      weeks.fold<int>(0, (m, w) => math.max(m, w.safeDue)),
    );
    final interval = (maxY / 4).toDouble();

    LineChartBarData line(int Function(WeekTrend w) valueOf, Color color) =>
        LineChartBarData(
          spots: [
            for (final (i, w) in weeks.indexed)
              FlSpot(i.toDouble(), valueOf(w).toDouble()),
          ],
          isCurved: true,
          preventCurveOverShooting: true,
          color: color,
          barWidth: 2.5,
          // One week is a single point: show the dot, a line needs two.
          dotData: FlDotData(show: n == 1),
          belowBarData: BarAreaData(
            show: true,
            color: color.withValues(alpha: 0.15),
          ),
        );

    return SizedBox(
      height: 200,
      child: LineChart(
        key: chartKey,
        LineChartData(
          minX: 0,
          // minX == maxX would be a zero-width axis.
          maxX: math.max(1, n - 1).toDouble(),
          minY: 0,
          maxY: maxY.toDouble(),
          lineTouchData: const LineTouchData(enabled: false),
          borderData: FlBorderData(show: false),
          gridData: _grid(interval),
          titlesData: _titles(
            context: context,
            leftInterval: interval,
            // 8 labels do not fit 360 px: every other week.
            bottomInterval: n > 5 ? 2 : 1,
            bottomLabel: (i) {
              if (i < 0 || i >= n) return null;
              final start = weeks[i].weekStart;
              return start == null ? '' : _dayMonthFormat.format(start);
            },
          ),
          lineBarsData: [
            line((w) => w.safeDue, AppColors.accentBlue),
            line((w) => w.safeOnTime, AppColors.primary),
          ],
        ),
      ),
    );
  }
}

/// Colored dot and label under a chart.
class ChartLegend extends StatelessWidget {
  const ChartLegend({super.key, required this.items});

  final List<(String, Color)> items;

  @override
  Widget build(BuildContext context) {
    final style = Theme.of(context).textTheme.bodySmall;
    return Wrap(
      spacing: 16,
      runSpacing: 4,
      children: [
        for (final (label, color) in items)
          Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              DecoratedBox(
                decoration: BoxDecoration(color: color, shape: BoxShape.circle),
                child: const SizedBox.square(dimension: 10),
              ),
              const SizedBox(width: 6),
              Text(label, style: style),
            ],
          ),
      ],
    );
  }
}
