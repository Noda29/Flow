import 'package:material_ui/material_ui.dart';

import '../widgets/flow_background.dart';

/// The page transitions of the app: those of the platform (a slide on iOS,
/// a fade forward on Android), each page on its own [FlowBackground].
///
/// Screens keep a transparent Scaffold so that the gradient shows. The
/// platform transitions are made for opaque pages: on iOS the new page slides
/// over the old one, which only moves a little. A transparent page would let
/// the old one show through it for the whole slide, so here every page brings
/// its own copy of the background.
PageTransitionsTheme flowPageTransitionsTheme() => PageTransitionsTheme(
  builders: {
    for (final MapEntry(:key, :value)
        in const PageTransitionsTheme().builders.entries)
      key: FlowPageTransitionsBuilder(value),
  },
);

/// The transition of [platform], with the page put on [FlowBackground].
class FlowPageTransitionsBuilder extends PageTransitionsBuilder {
  const FlowPageTransitionsBuilder(this.platform);

  /// The transition this one draws, with its timing.
  final PageTransitionsBuilder platform;

  @override
  Duration get transitionDuration => platform.transitionDuration;

  @override
  Duration get reverseTransitionDuration => platform.reverseTransitionDuration;

  @override
  DelegatedTransitionBuilder? get delegatedTransition =>
      platform.delegatedTransition;

  @override
  Widget buildTransitions<T>(
    PageRoute<T> route,
    BuildContext context,
    Animation<double> animation,
    Animation<double> secondaryAnimation,
    Widget child,
  ) => platform.buildTransitions(
    route,
    context,
    animation,
    secondaryAnimation,
    FlowBackground(child: child),
  );
}
