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
    required this.onPressed,
    this.color = AppColors.mutedForeground,
  });

  final IconData icon;
  final int count;

  /// What the button does (and what a screen reader says).
  final String tooltip;
  final VoidCallback onPressed;

  /// The colour of the icon and the number.
  final Color color;

  @override
  Widget build(BuildContext context) {
    return Tooltip(
      message: tooltip,
      child: TextButton.icon(
        onPressed: onPressed,
        style: TextButton.styleFrom(
          foregroundColor: color,
          minimumSize: const Size(48, 44),
          padding: const EdgeInsets.symmetric(horizontal: 12),
        ),
        icon: Icon(icon, size: 20),
        label: Text('$count'),
      ),
    );
  }
}
