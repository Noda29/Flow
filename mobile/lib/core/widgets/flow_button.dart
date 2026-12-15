import 'package:material_ui/material_ui.dart';

import '../theme/app_colors.dart';

enum FlowButtonVariant { primary, soft, outline, ghost }

enum FlowButtonSize {
  sm(32, 12),
  md(40, 16),
  lg(48, 24);

  const FlowButtonSize(this.height, this.horizontalPadding);

  final double height;
  final double horizontalPadding;
}

/// FLOW button (`Button` in the web app): `primary` is the violet gradient,
/// `soft` a violet tint, `outline` a white bordered button, `ghost` text only.
///
/// [loading] shows a spinner and blocks taps; `onPressed: null` disables it.
class FlowButton extends StatelessWidget {
  const FlowButton({
    super.key,
    required this.label,
    required this.onPressed,
    this.variant = FlowButtonVariant.primary,
    this.size = FlowButtonSize.md,
    this.icon,
    this.trailingIcon,
    this.loading = false,
    this.expand = false,
  });

  final String label;
  final VoidCallback? onPressed;
  final FlowButtonVariant variant;
  final FlowButtonSize size;
  final IconData? icon;
  final IconData? trailingIcon;
  final bool loading;

  /// Stretch to the parent's width.
  final bool expand;

  bool get _enabled => onPressed != null && !loading;

  @override
  Widget build(BuildContext context) {
    final foreground = switch (variant) {
      FlowButtonVariant.primary => AppColors.primaryForeground,
      FlowButtonVariant.soft => AppColors.primary,
      FlowButtonVariant.outline ||
      FlowButtonVariant.ghost => AppColors.foreground,
    };
    final decoration = switch (variant) {
      FlowButtonVariant.primary => const BoxDecoration(
        borderRadius: AppRadii.controlRadius,
        gradient: LinearGradient(
          colors: [AppColors.primary, AppColors.primaryGradientEnd],
        ),
      ),
      FlowButtonVariant.soft => const BoxDecoration(
        borderRadius: AppRadii.controlRadius,
        color: AppColors.primarySoft,
      ),
      FlowButtonVariant.outline => BoxDecoration(
        borderRadius: AppRadii.controlRadius,
        color: AppColors.surface,
        border: Border.all(color: AppColors.border),
      ),
      FlowButtonVariant.ghost => const BoxDecoration(
        borderRadius: AppRadii.controlRadius,
      ),
    };
    final textStyle =
        (size == FlowButtonSize.lg
                ? Theme.of(context).textTheme.titleMedium
                : Theme.of(context).textTheme.labelLarge)
            ?.copyWith(color: foreground, fontWeight: FontWeight.w600);
    final iconSize = size == FlowButtonSize.sm ? 16.0 : 20.0;

    final content = Row(
      mainAxisSize: expand ? MainAxisSize.max : MainAxisSize.min,
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        if (loading)
          SizedBox.square(
            dimension: iconSize - 2,
            child: CircularProgressIndicator(strokeWidth: 2, color: foreground),
          )
        else if (icon != null)
          Icon(icon, size: iconSize, color: foreground),
        if (loading || icon != null) const SizedBox(width: 8),
        Flexible(
          child: Text(
            label,
            style: textStyle,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
          ),
        ),
        if (trailingIcon != null) ...[
          const SizedBox(width: 8),
          Icon(trailingIcon, size: iconSize, color: foreground),
        ],
      ],
    );

    return Semantics(
      button: true,
      enabled: _enabled,
      child: Opacity(
        opacity: onPressed == null ? 0.5 : 1,
        child: DecoratedBox(
          decoration: decoration,
          child: Material(
            type: MaterialType.transparency,
            child: InkWell(
              borderRadius: AppRadii.controlRadius,
              onTap: _enabled ? onPressed : null,
              child: ConstrainedBox(
                constraints: BoxConstraints(minHeight: size.height),
                child: Padding(
                  padding: EdgeInsets.symmetric(
                    horizontal: size.horizontalPadding,
                  ),
                  child: Center(widthFactor: expand ? null : 1, child: content),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
