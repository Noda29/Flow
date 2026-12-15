import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Профиль». Owner: Бегайым. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class ProfileScreen extends StatelessWidget {
  const ProfileScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(title: 'Профиль', icon: Icons.person_outline);
  }
}
