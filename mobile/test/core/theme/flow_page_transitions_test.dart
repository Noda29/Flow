import 'dart:ui' as ui;

import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/theme/flow_page_transitions.dart';
import 'package:flow_mobile/core/widgets/flow_background.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

void main() {
  const shot = ValueKey('screen');
  final navigator = GlobalKey<NavigatorState>();

  /// The app's theme with an old page that is black from edge to edge, the
  /// way a page full of content hides what is behind it.
  Future<void> pumpOldPage(WidgetTester tester) async {
    await tester.pumpWidget(
      RepaintBoundary(
        key: shot,
        child: MaterialApp(
          navigatorKey: navigator,
          theme: AppTheme.light(useGoogleFonts: false),
          home: const Scaffold(
            body: ColoredBox(
              color: Color(0xFF000000),
              child: SizedBox.expand(),
            ),
          ),
        ),
      ),
    );
  }

  /// Opens a new page of the app: a Scaffold of the theme with a little text.
  void pushNewPage() => navigator.currentState!.push(
    MaterialPageRoute<void>(
      builder: (_) => const Scaffold(body: Center(child: Text('Новый'))),
    ),
  );

  /// The colour drawn on the screen at [x], [y] (fractions of its size).
  Future<Color> colorAt(WidgetTester tester, double x, double y) async {
    final boundary = tester.renderObject<RenderRepaintBoundary>(
      find.byKey(shot),
    );
    final image = (await tester.runAsync(() => boundary.toImage()))!;
    final bytes = (await tester.runAsync(
      () => image.toByteData(format: ui.ImageByteFormat.rawRgba),
    ))!;
    final px = (x * image.width).floor(), py = (y * image.height).floor();
    final i = (py * image.width + px) * 4;
    final color = Color.fromARGB(
      bytes.getUint8(i + 3),
      bytes.getUint8(i),
      bytes.getUint8(i + 1),
      bytes.getUint8(i + 2),
    );
    image.dispose();
    return color;
  }

  testWidgets(
    'should_hide_the_old_page_under_the_new_one_when_a_page_slides_in',
    (tester) async {
      await pumpOldPage(tester);
      pushNewPage();
      await tester.pump();
      // Half of the iOS slide: the new page covers the right of the screen.
      await tester.pump(const Duration(milliseconds: 250));
      expect(tester.getCenter(find.text('Новый')).dx, greaterThan(400));

      final color = await colorAt(tester, 0.9, 0.5);

      // The new page's own background, not the black old page through it.
      expect(color.computeLuminance(), greaterThan(0.5));
    },
    variant: TargetPlatformVariant.only(TargetPlatform.iOS),
  );

  testWidgets(
    'should_put_every_page_on_its_own_background_when_a_page_is_opened',
    (tester) async {
      await pumpOldPage(tester);
      pushNewPage();
      await tester.pumpAndSettle();

      expect(
        find.ancestor(
          of: find.text('Новый'),
          matching: find.byType(FlowBackground),
        ),
        findsOneWidget,
      );
    },
    variant: const TargetPlatformVariant({
      TargetPlatform.iOS,
      TargetPlatform.android,
    }),
  );

  testWidgets('should_go_back_when_the_page_is_swiped_from_the_left_edge', (
    tester,
  ) async {
    await pumpOldPage(tester);
    pushNewPage();
    await tester.pumpAndSettle();

    await tester.dragFrom(const Offset(5, 300), const Offset(500, 0));
    await tester.pumpAndSettle();

    expect(find.text('Новый'), findsNothing);
  }, variant: TargetPlatformVariant.only(TargetPlatform.iOS));

  test('should_keep_the_timing_of_the_platform_transition_when_wrapped', () {
    final theme = AppTheme.light(useGoogleFonts: false).pageTransitionsTheme;
    const platform = PageTransitionsTheme();

    for (final entry in platform.builders.entries) {
      final builder = theme.builders[entry.key]!;
      expect(
        builder,
        isA<FlowPageTransitionsBuilder>(),
        reason: '${entry.key}',
      );
      expect(builder.transitionDuration, entry.value.transitionDuration);
      expect(
        builder.reverseTransitionDuration,
        entry.value.reverseTransitionDuration,
      );
      // The old page moves along on its own transition (a fresh closure each
      // time on Android, so only its presence can be compared).
      expect(
        builder.delegatedTransition != null,
        entry.value.delegatedTransition != null,
      );
    }
  });
}
