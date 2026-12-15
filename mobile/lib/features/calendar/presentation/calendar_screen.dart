import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/stub_screen.dart';

/// «Календарь». Owner: Дауд. Replace the stub with the real screen;
/// keep the class name, app_router.dart already points here.
class CalendarScreen extends StatelessWidget {
  const CalendarScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const StubScreen(
      title: 'Календарь',
      icon: Icons.calendar_month_outlined,
    );
  }
}
