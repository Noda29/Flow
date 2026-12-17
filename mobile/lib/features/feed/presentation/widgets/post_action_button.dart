import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';

/// An icon and a number under a post: the heart with the likes, the bubble
/// with the comments. Pressing it is [onPressed].
class PostActionButton extends StatelessWidget {
  const PostActionButton({
    super.key,
    required this.icon,
    required this.count,
    required this.tooltip,
    this.semanticsLabel,
    required this.onPressed,
    this.color = AppColors.mutedForeground,
  });

  final IconData icon;
  final int count;

  /// What the button does: shown on a long press.
  final String tooltip;

  /// What a screen reader says instead of the bare number; [tooltip] when
  /// null. It should say what the number counts.
  final String? semanticsLabel;
  final VoidCallback onPressed;

  /// The colour of the icon and the number.
  final Color color;

  @override
  Widget build(BuildContext context) {
    return Tooltip(
      message: tooltip,
      // The tooltip would not reach the button's node: the button names
      // itself with the label of its number.
      excludeFromSemantics: true,
      child: TextButton.icon(
        onPressed: onPressed,
        style: TextButton.styleFrom(
          foregroundColor: color,
          minimumSize: const Size(48, 44),
          padding: const EdgeInsets.symmetric(horizontal: 12),
        ),
        icon: Icon(icon, size: 20),
        label: Text('$count', semanticsLabel: semanticsLabel ?? tooltip),
      ),
    );
  }
}
