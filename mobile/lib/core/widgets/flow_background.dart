import 'package:material_ui/material_ui.dart';

import '../theme/app_colors.dart';

/// The soft violet gradient behind every screen (as on all mockups).
/// Installed once in `MaterialApp.builder`, so screens keep a transparent Scaffold.
class FlowBackground extends StatelessWidget {
  const FlowBackground({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: const BoxDecoration(color: AppColors.background),
      child: DecoratedBox(
        decoration: const BoxDecoration(
          gradient: RadialGradient(
            center: Alignment(0.4, -0.8),
            radius: 1.1,
            colors: [AppColors.gradientTop, Color(0x00AAA0FF)],
            stops: [0, 0.6],
          ),
        ),
        child: DecoratedBox(
          decoration: const BoxDecoration(
            gradient: RadialGradient(
              center: Alignment(-1, 1),
              radius: 1.1,
              colors: [AppColors.gradientBottom, Color(0x00C8C3FF)],
              stops: [0, 0.6],
            ),
          ),
          child: child,
        ),
      ),
    );
  }
}
