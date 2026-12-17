import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../community_format.dart';

/// A round avatar with the initials of a chat's title.
class ChatAvatar extends StatelessWidget {
  const ChatAvatar({super.key, required this.title, this.size = 44});

  final String title;
  final double size;

  @override
  Widget build(BuildContext context) {
    return ExcludeSemantics(
      child: DecoratedBox(
        decoration: const BoxDecoration(
          color: AppColors.primarySoft,
          shape: BoxShape.circle,
        ),
        child: SizedBox.square(
          dimension: size,
          child: Center(
            child: Text(
              initialsOf(title),
              maxLines: 1,
              style: Theme.of(context).textTheme.labelLarge?.copyWith(
                color: AppColors.primary,
                fontWeight: FontWeight.w700,
              ),
            ),
          ),
        ),
      ),
    );
  }
}
