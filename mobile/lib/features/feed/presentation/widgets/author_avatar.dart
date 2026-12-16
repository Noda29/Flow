import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../feed_format.dart';

/// A round avatar with the initials of an author.
class AuthorAvatar extends StatelessWidget {
  const AuthorAvatar({super.key, required this.name, this.size = 40});

  final String name;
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
              initialsOf(name),
              maxLines: 1,
              style: Theme.of(context).textTheme.labelLarge?.copyWith(
                color: AppColors.primary,
                fontWeight: FontWeight.w700,
                fontSize: size < 36 ? 11 : null,
              ),
            ),
          ),
        ),
      ),
    );
  }
}
