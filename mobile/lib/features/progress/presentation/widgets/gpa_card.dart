import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../application/progress_providers.dart';
import '../../data/models/gpa_models.dart';
import 'fresh_state_view.dart';

/// «Средний балл (GPA)» on the 4.0 scale, as on the web. No grades yet
/// (`gpa == null`) is the empty state, not «0,0».
class GpaCard extends ConsumerWidget {
  const GpaCard({super.key});

  static const Key valueKey = Key('progress.gpa.value');

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return FlowCard(
      title: 'Средний балл (GPA)',
      child: FreshStateView<GpaSummary>(
        value: ref.watch(gpaProvider),
        isEmpty: (g) => !g.hasGpa,
        emptyTitle: 'Оценок пока нет',
        emptyMessage: 'GPA появится после первой оценённой работы',
        emptyIcon: Icons.school_outlined,
        onRetry: () => ref.invalidate(gpaProvider),
        loading: const Skeleton(height: 112),
        data: (g) => _GpaBody(summary: g),
      ),
    );
  }
}

class _GpaBody extends StatelessWidget {
  const _GpaBody({required this.summary});

  final GpaSummary summary;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Semantics(
          label:
              'GPA ${formatGpaPoints(summary.gpa)} из '
              '${formatGpaPoints(summary.maxPoints)}',
          child: Text.rich(
            TextSpan(
              children: [
                TextSpan(
                  text: formatGpaPoints(summary.gpa),
                  style: text.displaySmall?.copyWith(
                    color: AppColors.primary,
                    fontWeight: FontWeight.w700,
                  ),
                ),
                TextSpan(
                  text: ' / ${formatGpaPoints(summary.maxPoints)}',
                  style: text.titleMedium?.copyWith(
                    color: AppColors.mutedForeground,
                  ),
                ),
              ],
            ),
            key: GpaCard.valueKey,
          ),
        ),
        const SizedBox(height: 12),
        for (final c in summary.courses) _CourseRow(course: c),
      ],
    );
  }
}

class _CourseRow extends StatelessWidget {
  const _CourseRow({required this.course});

  final CourseGpa course;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final graded = course.isGraded;
    final percent = (course.finalPercent ?? 0).clamp(0, 100).round();
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        children: [
          Expanded(
            child: Text(
              course.subjectName,
              style: text.bodyMedium,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
            ),
          ),
          const SizedBox(width: 12),
          Text(
            graded
                ? '$percent% → ${formatGpaPoints(course.points)}'
                : 'нет оценок',
            style: graded
                ? text.bodyMedium?.copyWith(fontWeight: FontWeight.w600)
                : text.bodyMedium?.copyWith(color: AppColors.mutedForeground),
          ),
        ],
      ),
    );
  }
}
