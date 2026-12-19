import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../application/progress_providers.dart';
import 'widgets/gpa_card.dart';
import 'widgets/progress_cards.dart';

/// «Прогресс» (students only). Each card is one analytics query of the
/// backend and has its own loading / empty / error state.
/// Mock-up bugs fixed as on the web: every card appears once and done never
/// exceeds total.
class ProgressScreen extends ConsumerWidget {
  const ProgressScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return Scaffold(
      appBar: AppBar(title: const Text('Прогресс')),
      body: RefreshIndicator(
        onRefresh: () => _refresh(ref),
        child: ListView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
          children: const [
            MonthCard(),
            SizedBox(height: 16),
            WeekCard(),
            SizedBox(height: 16),
            TrendCard(),
            SizedBox(height: 16),
            CoursesCard(),
            SizedBox(height: 16),
            GpaCard(),
          ],
        ),
      ),
    );
  }

  /// Reloads all cards; errors stay on the cards (ErrorView).
  static Future<void> _refresh(WidgetRef ref) async {
    ref
      ..invalidate(monthProgressProvider)
      ..invalidate(weekLoadProvider)
      ..invalidate(weekTrendProvider)
      ..invalidate(courseProgressProvider)
      ..invalidate(gpaProvider);
    await Future.wait<void>([
      ref.read(monthProgressProvider.future).then((_) {}, onError: (_) {}),
      ref.read(weekLoadProvider.future).then((_) {}, onError: (_) {}),
      ref.read(weekTrendProvider.future).then((_) {}, onError: (_) {}),
      ref.read(courseProgressProvider.future).then((_) {}, onError: (_) {}),
      ref.read(gpaProvider.future).then((_) {}, onError: (_) {}),
    ]);
  }
}
