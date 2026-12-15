import 'package:material_ui/material_ui.dart';

import '../theme/app_colors.dart';

/// FLOW wordmark with the violet sparkle and «знания в движении».
class FlowLogo extends StatelessWidget {
  const FlowLogo({super.key, this.compact = false});

  final bool compact;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Semantics(
      label: 'FLOW — знания в движении',
      excludeSemantics: true,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisSize: MainAxisSize.min,
        children: [
          Row(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                'FLOW',
                style: text.headlineMedium?.copyWith(letterSpacing: -0.5),
              ),
              const Icon(
                Icons.auto_awesome,
                size: 18,
                color: AppColors.primary,
              ),
            ],
          ),
          if (!compact)
            Text(
              'знания в движении',
              style: text.labelSmall?.copyWith(
                color: AppColors.mutedForeground,
                fontSize: 10,
                fontWeight: FontWeight.w600,
              ),
            ),
        ],
      ),
    );
  }
}
