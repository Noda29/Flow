import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Заметки». Owner: Дауд. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class NotesScreen extends StatelessWidget {
  const NotesScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(title: 'Заметки', icon: Icons.lightbulb_outline);
  }
}
