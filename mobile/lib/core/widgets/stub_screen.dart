import 'package:material_ui/material_ui.dart';

import 'async_state_view.dart';

/// Placeholder screen «Скоро» for a feature that is not built yet.
/// The feature owner replaces it with the real screen in their own folder;
/// the route in app_router.dart already points to that screen class.
class StubScreen extends StatelessWidget {
  const StubScreen({
    super.key,
    required this.title,
    this.icon = Icons.construction_outlined,
    this.message = 'Экран в разработке и скоро появится',
  });

  final String title;
  final IconData icon;
  final String message;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text(title)),
      body: EmptyView(title: 'Скоро', message: message, icon: icon),
    );
  }
}
