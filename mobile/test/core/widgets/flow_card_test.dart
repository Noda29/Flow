import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/flow_card.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

/// Cards one under another, as in a list of tasks or notes.
Future<void> _pumpCards(WidgetTester tester, List<Widget> cards) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  await tester.pumpWidget(
    MaterialApp(
      theme: AppTheme.light(useGoogleFonts: false),
      home: Scaffold(
        body: Column(
          children: [
            for (final card in cards)
              Padding(padding: const EdgeInsets.all(8), child: card),
          ],
        ),
      ),
    ),
  );
}

void main() {
  group('screen reader', () {
    testWidgets('should_call_a_card_a_button_when_it_has_onTap', (
      tester,
    ) async {
      final semantics = tester.ensureSemantics();
      await _pumpCards(tester, [
        FlowCard(
          key: const Key('first'),
          onTap: () {},
          child: const Text('Первая'),
        ),
        FlowCard(
          key: const Key('second'),
          onTap: () {},
          child: const Text('Вторая'),
        ),
      ]);

      expect(
        tester.getSemantics(find.byKey(const Key('first'))),
        isSemantics(label: 'Первая', isButton: true, hasTapAction: true),
      );
      expect(
        tester.getSemantics(find.byKey(const Key('second'))),
        isSemantics(label: 'Вторая', isButton: true, hasTapAction: true),
      );
      semantics.dispose();
    });

    testWidgets('should_not_call_a_card_a_button_when_it_has_no_onTap', (
      tester,
    ) async {
      final semantics = tester.ensureSemantics();
      await _pumpCards(tester, [const FlowCard(child: Text('Только текст'))]);

      expect(
        tester.getSemantics(find.text('Только текст')),
        isSemantics(label: 'Только текст', isButton: false),
      );
      semantics.dispose();
    });
  });
}
