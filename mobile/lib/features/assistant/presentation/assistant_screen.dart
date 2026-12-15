import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Помощник Флоу». Owner: Эльдар. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class AssistantScreen extends StatelessWidget {
  const AssistantScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(
      title: 'Помощник Флоу',
      icon: Icons.auto_awesome_outlined,
    );
  }
}
