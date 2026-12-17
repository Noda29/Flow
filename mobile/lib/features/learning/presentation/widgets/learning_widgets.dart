import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../data/models/learning_models.dart';

const Map<String, String> _currencyLabels = {'KGS': 'сом'};

/// «сом» for `KGS`; unknown codes are shown as is.
String currencyLabel(String currency) => _currencyLabels[currency] ?? currency;

/// «38 500 сом»: whole amounts without «,00» (web `formatMoney`).
String formatMoney(double amount, [String currency = 'KGS']) {
  final number = NumberFormat('#,##0.##', 'ru').format(amount);
  return '$number ${currencyLabel(currency)}';
}

String formatTime(DateTime? d) =>
    d == null ? '' : DateFormat.Hm('ru').format(d);

String formatDayMonth(DateTime? d) =>
    d == null ? '' : DateFormat('d MMMM', 'ru').format(d);

/// White rounded row inside a tab.
class LearningTile extends StatelessWidget {
  const LearningTile({super.key, required this.child, this.onTap});

  final Widget child;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) => Material(
    color: AppColors.surface,
    shape: const RoundedRectangleBorder(borderRadius: AppRadii.cardRadius),
    clipBehavior: Clip.antiAlias,
    child: InkWell(
      onTap: onTap,
      child: Padding(padding: const EdgeInsets.all(12), child: child),
    ),
  );
}

/// A lesson: colored type icon, time, subject, type, room and teacher.
/// [showDate] adds the day for the week view.
class LessonTile extends StatelessWidget {
  const LessonTile({super.key, required this.lesson, this.showDate = false});

  final Lesson lesson;
  final bool showDate;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final style = EntityStyles.lessonTypeOf(lesson.type);
    final time =
        '${formatTime(lesson.startsAt)} – ${formatTime(lesson.endsAt)}';
    return LearningTile(
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          DecoratedBox(
            decoration: BoxDecoration(
              color: style.color,
              borderRadius: AppRadii.controlRadius,
            ),
            child: const Padding(
              padding: EdgeInsets.all(10),
              child: Icon(
                Icons.menu_book_outlined,
                size: 20,
                color: AppColors.primaryForeground,
              ),
            ),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  showDate ? '${formatDayMonth(lesson.startsAt)}, $time' : time,
                  style: text.bodySmall,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
                Text(
                  lesson.subjectName,
                  style: text.titleSmall,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                ),
                if (lesson.topic != null && lesson.topic!.isNotEmpty)
                  Text(
                    lesson.topic!,
                    style: text.bodySmall,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                const SizedBox(height: 4),
                Wrap(
                  spacing: 8,
                  runSpacing: 4,
                  crossAxisAlignment: WrapCrossAlignment.center,
                  children: [
                    FlowBadge.lessonType(lesson.type),
                    if (lesson.roomCode != null)
                      Text('Ауд. ${lesson.roomCode}', style: text.bodySmall),
                    if (lesson.groupCode != null)
                      Text(lesson.groupCode!, style: text.bodySmall),
                  ],
                ),
                if (lesson.teacherName != null)
                  Text(
                    lesson.teacherName!,
                    style: text.bodySmall,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// Final grade bar: «нет оценок» until something is graded.
class PercentBar extends StatelessWidget {
  const PercentBar({super.key, required this.grade});

  final StudentGrade grade;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    if (!grade.hasWorks) {
      return Text('нет оценок', style: text.bodySmall);
    }
    final p = grade.percent;
    return Semantics(
      label: 'Итог $p%',
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          SizedBox(
            width: 64,
            child: ClipRRect(
              borderRadius: AppRadii.controlRadius,
              child: LinearProgressIndicator(
                value: p / 100,
                minHeight: 8,
                color: EntityStyles.gradeColor(p),
                backgroundColor: AppColors.primarySoft,
              ),
            ),
          ),
          const SizedBox(width: 8),
          SizedBox(
            width: 40,
            child: Text(
              '$p%',
              textAlign: TextAlign.right,
              style: text.titleSmall,
            ),
          ),
        ],
      ),
    );
  }
}
