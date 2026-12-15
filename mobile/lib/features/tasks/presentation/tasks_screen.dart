import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Задачи». Owner: Дауд. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class TasksScreen extends StatelessWidget {
  const TasksScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(title: 'Задачи', icon: Icons.checklist);
  }
}
