import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../application/learning_providers.dart';
import '../../data/models/learning_models.dart';
import '../widgets/learning_widgets.dart';

/// «Предметы»: courses of the student's group, or the teacher's own courses.
class SubjectsTab extends ConsumerWidget {
  const SubjectsTab({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final text = Theme.of(context).textTheme;
    return AsyncStateView<List<Course>>(
      value: ref.watch(myCoursesProvider),
      isEmpty: (list) => list.isEmpty,
      emptyTitle: 'Предметов пока нет',
      emptyIcon: Icons.menu_book_outlined,
      onRetry: () => ref.invalidate(myCoursesProvider),
      data: (courses) => ListView.separated(
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 24),
        itemCount: courses.length,
        separatorBuilder: (_, _) => const SizedBox(height: 8),
        itemBuilder: (_, i) {
          final c = courses[i];
          return LearningTile(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Expanded(
                      child: Text(
                        c.subjectName,
                        style: text.titleSmall,
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                      ),
                    ),
                    if (c.groupCode != null) ...[
                      const SizedBox(width: 8),
                      FlowBadge(label: c.groupCode!, tone: FlowTone.gray),
                    ],
                  ],
                ),
                if (c.teacherName != null) ...[
                  const SizedBox(height: 8),
                  Row(
                    children: [
                      CircleAvatar(
                        radius: 14,
                        backgroundColor: AppColors.primarySoft,
                        foregroundColor: AppColors.primary,
                        child: Text(
                          c.teacherName!.trim().isEmpty
                              ? '?'
                              : c.teacherName!.trim()[0].toUpperCase(),
                          style: text.labelSmall,
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: Text(
                          c.teacherName!,
                          style: text.bodySmall,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                    ],
                  ),
                ],
              ],
            ),
          );
        },
      ),
    );
  }
}
