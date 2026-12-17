import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/learning_providers.dart';
import '../../data/models/learning_models.dart';
import '../widgets/learning_widgets.dart';

/// «Оценки»: a student sees the own final grade per course; a teacher or a
/// curator sees the list of the group per course (backend PR #27).
class GradesTab extends ConsumerWidget {
  const GradesTab({super.key, required this.isStudent});

  final bool isStudent;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return AsyncStateView<List<Course>>(
      value: ref.watch(myCoursesProvider),
      isEmpty: (list) => list.isEmpty,
      emptyTitle: 'Оценок пока нет',
      emptyIcon: Icons.emoji_events_outlined,
      onRetry: () => ref.invalidate(myCoursesProvider),
      data: (courses) => ListView.separated(
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 24),
        itemCount: courses.length,
        separatorBuilder: (_, _) => SizedBox(height: isStudent ? 8 : 20),
        itemBuilder: (_, i) => isStudent
            ? _MyGradeRow(course: courses[i])
            : _GroupGrades(course: courses[i]),
      ),
    );
  }
}

class _MyGradeRow extends ConsumerWidget {
  const _MyGradeRow({required this.course});

  final Course course;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final text = Theme.of(context).textTheme;
    final grade = ref.watch(myGradeProvider(course.id));
    final loaded = grade.hasValue && !grade.hasError;

    final Widget trailing;
    if (grade.hasError) {
      trailing = IconButton(
        tooltip: 'Повторить',
        onPressed: () => ref.invalidate(myGradeProvider(course.id)),
        icon: const Icon(Icons.refresh, color: AppColors.danger),
      );
    } else if (loaded) {
      trailing = PercentBar(grade: grade.requireValue);
    } else {
      trailing = const Skeleton(height: 24, width: 112);
    }

    return LearningTile(
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  course.subjectName,
                  style: text.titleSmall,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                ),
                Text(
                  loaded
                      ? 'Оценено работ: ${grade.requireValue.gradedWorks}'
                      : grade.hasError
                      ? 'Не удалось загрузить'
                      : (course.teacherName ?? ''),
                  style: text.bodySmall?.copyWith(
                    color: grade.hasError ? AppColors.danger : null,
                  ),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ],
            ),
          ),
          const SizedBox(width: 8),
          trailing,
        ],
      ),
    );
  }
}

class _GroupGrades extends ConsumerWidget {
  const _GroupGrades({required this.course});

  final Course course;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final text = Theme.of(context).textTheme;
    final grades = ref.watch(courseGradesProvider(course.id));

    final Widget body;
    if (grades.hasError) {
      body = Column(
        children: [
          Text(
            ApiException.messageOf(
              grades.error,
              fallback: 'Не удалось загрузить оценки',
            ),
            style: text.bodySmall?.copyWith(color: AppColors.danger),
            textAlign: TextAlign.center,
          ),
          const SizedBox(height: 8),
          FlowButton(
            label: 'Повторить',
            icon: Icons.refresh,
            variant: FlowButtonVariant.soft,
            size: FlowButtonSize.sm,
            onPressed: () => ref.invalidate(courseGradesProvider(course.id)),
          ),
        ],
      );
    } else if (!grades.hasValue) {
      body = const Skeleton(height: 96, radius: AppRadii.cardRadius);
    } else if (grades.requireValue.isEmpty) {
      body = Text('В группе пока нет студентов', style: text.bodySmall);
    } else {
      body = LearningTile(
        child: Column(
          children: [
            for (final g in grades.requireValue)
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 6),
                child: Row(
                  children: [
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            g.studentName,
                            style: text.bodyMedium,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                          ),
                          Text(
                            'Работ: ${g.gradedWorks}',
                            style: text.bodySmall,
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(width: 8),
                    PercentBar(grade: g),
                  ],
                ),
              ),
          ],
        ),
      );
    }

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text.rich(
          TextSpan(
            text: course.subjectName,
            style: text.titleSmall,
            children: [
              if (course.groupCode != null)
                TextSpan(
                  text: ' · ${course.groupCode}',
                  style: text.bodySmall,
                ),
            ],
          ),
          maxLines: 2,
          overflow: TextOverflow.ellipsis,
        ),
        const SizedBox(height: 8),
        body,
      ],
    );
  }
}
