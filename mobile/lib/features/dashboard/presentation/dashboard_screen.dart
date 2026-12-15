import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Главная». Owner: Бегайым. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class DashboardScreen extends StatelessWidget {
  const DashboardScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(title: 'Главная', icon: Icons.home_outlined);
  }
}
