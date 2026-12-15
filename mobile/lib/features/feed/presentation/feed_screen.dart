import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Лента». Owner: Дауд. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class FeedScreen extends StatelessWidget {
  const FeedScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(title: 'Лента', icon: Icons.dynamic_feed_outlined);
  }
}
