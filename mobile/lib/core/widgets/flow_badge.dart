import 'package:material_ui/material_ui.dart';

import '../theme/app_colors.dart';

/// Rounded status pill: `FlowBadge(label: 'Готово', tone: FlowTone.green)`.
/// For task statuses use [FlowBadge.taskStatus].
class FlowBadge extends StatelessWidget {
  const FlowBadge({
    super.key,
    required this.label,
    this.tone = FlowTone.violet,
    this.icon,
  });

  /// Badge of a `TaskStatus` value (TODO / IN_PROGRESS / SUBMITTED / DONE).
  factory FlowBadge.taskStatus(String? status, {Key? key}) {
    final style = EntityStyles.taskStatusOf(status);
    return FlowBadge(key: key, label: style.label, tone: style.tone);
  }

  /// Badge of a lesson type (LECTURE / PRACTICE / LAB_WORK / EXAM).
  factory FlowBadge.lessonType(String? type, {Key? key}) {
    final style = EntityStyles.lessonTypeOf(type);
    return FlowBadge(key: key, label: style.label, tone: style.tone);
  }

  final String label;
  final FlowTone tone;
  final IconData? icon;

  @override
  Widget build(BuildContext context) {
    final style = Theme.of(context).textTheme.labelSmall
        ?.copyWith(color: tone.foreground, fontWeight: FontWeight.w600);
    return DecoratedBox(
      decoration: ShapeDecoration(
        color: tone.background,
        shape: const StadiumBorder(),
      ),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (icon != null) ...[
              Icon(icon, size: 14, color: tone.foreground),
              const SizedBox(width: 4),
            ],
            Flexible(
              child: Text(
                label,
                style: style,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
