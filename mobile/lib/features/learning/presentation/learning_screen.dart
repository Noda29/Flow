import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Обучение». Owner: Бегайым. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class LearningScreen extends StatelessWidget {
  const LearningScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(title: 'Обучение', icon: Icons.menu_book_outlined);
  }
}
