import 'package:material_ui/material_ui.dart';

import '../theme/app_colors.dart';

/// Translucent white card with the FLOW shadow (`Card` in the web app).
///
/// Optional [title] and [trailing] (e.g. «Все задачи ›») form the card header.
class FlowCard extends StatelessWidget {
  const FlowCard({
    super.key,
    required this.child,
    this.title,
    this.trailing,
    this.onTap,
    this.padding = const EdgeInsets.all(16),
    this.color = AppColors.cardFill,
  });

  final Widget child;
  final String? title;
  final Widget? trailing;
  final VoidCallback? onTap;
  final EdgeInsetsGeometry padding;
  final Color color;

  @override
  Widget build(BuildContext context) {
    Widget content = child;
    if (title != null || trailing != null) {
      content = Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        mainAxisSize: MainAxisSize.min,
        children: [
          Row(
            children: [
              if (title != null)
                Expanded(
                  child: Text(
                    title!,
                    style: Theme.of(context).textTheme.titleMedium,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                )
              else
                const Spacer(),
              ?trailing,
            ],
          ),
          const SizedBox(height: 12),
          child,
        ],
      );
    }

    final tappable = onTap != null;
    return Semantics(
      // A card that can be pressed is one element and a button for a screen
      // reader, as a ListTile or a FlowButton is; the InkWell alone gives it
      // only the tap. Null leaves a card without onTap as it was.
      container: tappable,
      button: tappable ? true : null,
      child: DecoratedBox(
        decoration: const BoxDecoration(
          borderRadius: AppRadii.cardRadius,
          boxShadow: AppShadows.card,
        ),
        child: Material(
          color: color,
          shape: const RoundedRectangleBorder(
            borderRadius: AppRadii.cardRadius,
            side: BorderSide(color: AppColors.cardBorder),
          ),
          clipBehavior: Clip.antiAlias,
          child: InkWell(
            onTap: onTap,
            child: Padding(padding: padding, child: content),
          ),
        ),
      ),
    );
  }
}
