import 'dart:math' as math;

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../application/progress_providers.dart';
import '../../data/models/progress_models.dart';
import 'fresh_state_view.dart';
import 'progress_charts.dart';

/// «Мой прогресс»: tasks done this month.
class MonthCard extends ConsumerWidget {
  const MonthCard({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return FlowCard(
      title: 'Мой прогресс',
      child: FreshStateView<MonthProgress>(
        value: ref.watch(monthProgressProvider),
        onRetry: () => ref.invalidate(monthProgressProvider),
        loading: const Skeleton(height: 120),
        data: MonthRing.new,
      ),
    );
  }
}

/// «Статистика недели»: deadlines per day; total in the header.
class WeekCard extends ConsumerWidget {
  const WeekCard({super.key});

  static const Key totalKey = Key('progress.week.total');

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final week = ref.watch(weekLoadProvider);
    // The counter belongs to the chart: no chart (loading, error, no days)
    // → no «дедлайнов: 0» that would look like real data.
    final shown =
        week.hasValue &&
        !week.isLoading &&
        !week.hasError &&
        week.requireValue.chartDays.isNotEmpty;
    final total = shown ? math.max(0, week.requireValue.total) : null;
    return FlowCard(
      title: 'Статистика недели',
      trailing: total == null
          ? null
          : Text(
              'дедлайнов: $total',
              key: totalKey,
              style: Theme.of(context).textTheme.bodySmall,
            ),
      child: FreshStateView<WeekLoad>(
        value: week,
        isEmpty: (w) => w.chartDays.isEmpty,
        emptyTitle: 'Нет данных за неделю',
        emptyIcon: Icons.bar_chart,
        onRetry: () => ref.invalidate(weekLoadProvider),
        loading: const Skeleton(height: 190),
        data: WeekLoadChart.new,
      ),
    );
  }
}

/// «Сдано вовремя по неделям»: trend chart, change and running total.
class TrendCard extends ConsumerWidget {
  const TrendCard({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return FlowCard(
      title: 'Сдано вовремя по неделям',
      child: FreshStateView<List<WeekTrend>>(
        value: ref.watch(weekTrendProvider),
        isEmpty: (weeks) => weeks.isEmpty,
        emptyTitle: 'Пока нет данных за прошлые недели',
        emptyIcon: Icons.show_chart,
        onRetry: () => ref.invalidate(weekTrendProvider),
        loading: const Skeleton(height: 200),
        data: (weeks) => _TrendView(weeks),
      ),
    );
  }
}

class _TrendView extends StatelessWidget {
  const _TrendView(this.weeks);

  final List<WeekTrend> weeks;

  @override
  Widget build(BuildContext context) {
    final last = weeks.last;
    final change = last.changeFromPrevious;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            FlowBadge(
              label:
                  'Вовремя всего: ${last.cumulativeOnTime < 0 ? 0 : last.cumulativeOnTime}',
              icon: Icons.check_circle_outline,
            ),
            FlowBadge(
              label: 'Эта неделя: ${last.safeOnTime} из ${last.safeDue}',
              tone: FlowTone.gray,
            ),
            if (change != null && change != 0)
              FlowBadge(
                label: '${change > 0 ? '+' : ''}$change к прошлой неделе',
                icon: change > 0 ? Icons.trending_up : Icons.trending_down,
                tone: change > 0 ? FlowTone.green : FlowTone.red,
              ),
          ],
        ),
        const SizedBox(height: 12),
        TrendChart(weeks),
        const SizedBox(height: 8),
        const ChartLegend(
          items: [
            ('Дедлайнов', AppColors.accentBlue),
            ('Вовремя', AppColors.primary),
          ],
        ),
      ],
    );
  }
}

/// «Успеваемость по предметам»: tasks done and score vs. group average.
class CoursesCard extends ConsumerWidget {
  const CoursesCard({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return FlowCard(
      title: 'Успеваемость по предметам',
      child: FreshStateView<List<CourseProgress>>(
        value: ref.watch(courseProgressProvider),
        isEmpty: (courses) => courses.isEmpty,
        emptyTitle: 'Предметов пока нет',
        emptyIcon: Icons.menu_book_outlined,
        onRetry: () => ref.invalidate(courseProgressProvider),
        loading: const Column(
          children: [
            Skeleton(height: 96),
            SizedBox(height: 8),
            Skeleton(height: 96),
          ],
        ),
        data: (courses) => Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            for (final (i, c) in courses.indexed) ...[
              if (i > 0) const SizedBox(height: 8),
              CourseTile(c, key: ValueKey('course.${c.courseId}')),
            ],
          ],
        ),
      ),
    );
  }
}

class CourseTile extends StatelessWidget {
  const CourseTile(this.course, {super.key});

  final CourseProgress course;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final tasks = course.tasks;
    final mine = course.myPercent;
    return DecoratedBox(
      decoration: const BoxDecoration(
        color: AppColors.surface,
        borderRadius: AppRadii.controlRadius,
      ),
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Expanded(
                  child: Text(
                    course.subjectName,
                    style: text.titleSmall,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
                const SizedBox(width: 8),
                Text(
                  'задач ${tasks.done} из ${tasks.total}',
                  style: text.bodySmall,
                ),
              ],
            ),
            const SizedBox(height: 10),
            ScoreBar(
              label: 'Мой балл',
              percent: mine,
              color: mine == null
                  ? AppColors.primary
                  : EntityStyles.gradeColor(mine),
            ),
            const SizedBox(height: 8),
            ScoreBar(
              label: 'Средний по группе',
              percent: course.groupPercent,
              color: AppColors.accentBlue,
            ),
          ],
        ),
      ),
    );
  }
}

/// Label, value and a thin bar. A null percent means «no grades yet» (—).
class ScoreBar extends StatelessWidget {
  const ScoreBar({
    super.key,
    required this.label,
    required this.percent,
    required this.color,
  });

  final String label;
  final int? percent;
  final Color color;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Semantics(
      label: '$label: ${percent == null ? 'нет оценок' : '$percent%'}',
      excludeSemantics: true,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  label,
                  style: text.bodySmall,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ),
              Text(
                percent == null ? '—' : '$percent%',
                style: text.labelMedium,
              ),
            ],
          ),
          const SizedBox(height: 4),
          ClipRRect(
            borderRadius: BorderRadius.circular(4),
            child: LinearProgressIndicator(
              value: (percent ?? 0) / 100,
              minHeight: 8,
              color: color,
              backgroundColor: AppColors.primarySoft,
            ),
          ),
        ],
      ),
    );
  }
}
