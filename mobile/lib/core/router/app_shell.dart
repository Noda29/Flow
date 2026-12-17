import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../auth/auth_notifier.dart';
import '../auth/user.dart';
import 'app_routes.dart';

/// One bottom navigation tab.
class ShellTab {
  const ShellTab(
    this.path,
    this.label,
    this.icon,
    this.selectedIcon, [
    this.area,
  ]);

  final String path;
  final String label;
  final IconData icon;
  final IconData selectedIcon;

  /// If set, the tab is shown only to roles allowed in this area.
  final AppArea? area;
}

const List<ShellTab> shellTabs = [
  ShellTab(AppRoutes.dashboard, 'Главная', Icons.home_outlined, Icons.home),
  ShellTab(
    AppRoutes.learning,
    'Обучение',
    Icons.menu_book_outlined,
    Icons.menu_book,
    AppArea.learning,
  ),
  ShellTab(
    AppRoutes.tasks,
    'Задачи',
    Icons.checklist_outlined,
    Icons.checklist,
  ),
  ShellTab(
    AppRoutes.progress,
    'Прогресс',
    Icons.emoji_events_outlined,
    Icons.emoji_events,
    AppArea.progress,
  ),
  ShellTab(AppRoutes.more, 'Ещё', Icons.more_horiz, Icons.more_horiz),
];

/// Tabs visible to [role].
List<ShellTab> tabsFor(UserRole role) => [
  for (final tab in shellTabs)
    if (tab.area == null || role.canAccess(tab.area!)) tab,
];

/// Index of the tab that owns [location] (`/more/notes` → «Ещё»).
int selectedTabIndex(List<ShellTab> tabs, String location) {
  for (var i = 0; i < tabs.length; i++) {
    final path = tabs[i].path;
    if (path == AppRoutes.dashboard) continue;
    if (location == path || location.startsWith('$path/')) return i;
  }
  return 0;
}

/// Scaffold with the bottom navigation bar around every signed-in screen.
class AppShell extends ConsumerWidget {
  const AppShell({super.key, required this.location, required this.child});

  final String location;
  final Widget child;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final role = ref.watch(authProvider).user?.role ?? UserRole.unknown;
    final tabs = tabsFor(role);
    final index = selectedTabIndex(tabs, location);

    return Scaffold(
      // The screens' own messenger: a screen's SnackBar is shown in the
      // screen's Scaffold, above its own buttons (a FloatingActionButton
      // makes room for it). The app's messenger would show it in this
      // Scaffold, over them.
      body: ScaffoldMessenger(child: child),
      bottomNavigationBar: NavigationBar(
        selectedIndex: index,
        onDestinationSelected: (i) => context.go(tabs[i].path),
        destinations: [
          for (final tab in tabs)
            NavigationDestination(
              icon: Icon(tab.icon),
              selectedIcon: Icon(tab.selectedIcon),
              label: tab.label,
            ),
        ],
      ),
    );
  }
}
