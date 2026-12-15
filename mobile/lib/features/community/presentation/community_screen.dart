import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Чаты». Owner: Дауд. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class CommunityScreen extends StatelessWidget {
  const CommunityScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(title: 'Чаты', icon: Icons.forum_outlined);
  }
}
