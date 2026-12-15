import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Уведомления». Owner: Эльдар. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class NotificationsScreen extends StatelessWidget {
  const NotificationsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(
      title: 'Уведомления',
      icon: Icons.notifications_none,
    );
  }
}
