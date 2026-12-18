import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/auth/auth_notifier.dart';
import '../../../core/auth/user.dart';
import 'tabs/attendance_tab.dart';
import 'tabs/grades_tab.dart';
import 'tabs/materials_tab.dart';
import 'tabs/payment_tab.dart';
import 'tabs/schedule_tab.dart';
import 'tabs/subjects_tab.dart';

/// «Обучение» (docs/design/learning.jpg): Расписание, Предметы, Оценки,
/// Посещаемость, Материалы and, for students, Оплата. On a phone the tabs are a
/// scrollable bar above the content instead of the web's side column.
class LearningScreen extends ConsumerWidget {
  const LearningScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final role = ref.watch(authProvider).user?.role ?? UserRole.unknown;
    final isStudent = role == UserRole.student;
    // Payments are a student area (web `ACCESS.payment`).
    final tabs = <(String, Widget)>[
      ('Расписание', const ScheduleTab()),
      ('Предметы', const SubjectsTab()),
      ('Оценки', GradesTab(isStudent: isStudent)),
      ('Посещаемость', AttendanceTab(isStudent: isStudent)),
      ('Материалы', const MaterialsTab()),
      if (isStudent) ('Оплата', const PaymentTab()),
    ];

    return DefaultTabController(
      // A new controller when the set of tabs changes (another role).
      key: ValueKey(tabs.length),
      length: tabs.length,
      child: Scaffold(
        appBar: AppBar(
          title: const Text('Обучение'),
          bottom: TabBar(
            isScrollable: true,
            tabAlignment: TabAlignment.start,
            tabs: [for (final t in tabs) Tab(text: t.$1)],
          ),
        ),
        body: TabBarView(children: [for (final t in tabs) t.$2]),
      ),
    );
  }
}
