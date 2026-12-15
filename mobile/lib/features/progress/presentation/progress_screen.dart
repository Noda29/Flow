import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Прогресс». Owner: Эльдар. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class ProgressScreen extends StatelessWidget {
  const ProgressScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(
      title: 'Прогресс',
      icon: Icons.emoji_events_outlined,
    );
  }
}
