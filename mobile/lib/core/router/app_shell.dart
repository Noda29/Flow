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

/// Every tab, in the order of the branches of [tabsRoute].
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

/// Index in [tabs] of the tab whose branch is [branch] (an index in
/// [shellTabs]); the first tab if that one is hidden.
int selectedTabIndex(List<ShellTab> tabs, int branch) {
  final index = tabs.indexOf(shellTabs[branch]);
  return index < 0 ? 0 : index;
}

/// The signed-in part of the router: one branch per entry of [shellTabs], in
/// the same order.
///
/// Every tab keeps its own navigator for as long as the user is signed in,
/// so a tab switch neither rebuilds a screen (nor loads its data again) nor
/// leaves a screen opened in one tab on top of another.
StatefulShellRoute tabsRoute({required List<StatefulShellBranch> branches}) {
  assert(branches.length == shellTabs.length, 'one branch per tab');
  return StatefulShellRoute(
    builder: (context, state, navigationShell) =>
        AppShell(navigationShell: navigationShell),
    navigatorContainerBuilder: (context, navigationShell, children) =>
        _TabStack(index: navigationShell.currentIndex, children: children),
    branches: branches,
  );
}

/// The tabs' navigators, one above the other; only the open one is shown.
class _TabStack extends StatelessWidget {
  const _TabStack({required this.index, required this.children});

  final int index;
  final List<Widget> children;

  @override
  Widget build(BuildContext context) => IndexedStack(
    index: index,
    children: [
      for (var i = 0; i < children.length; i++)
        Offstage(
          offstage: i != index,
          // A hidden tab keeps its screens but runs no animations.
          child: TickerMode(
            enabled: i == index,
            // Each tab's own messenger: a screen's SnackBar is shown in the
            // screen's Scaffold, above its own buttons (a
            // FloatingActionButton makes room for it), and stays in its tab.
            // The app's messenger would show it in the shell's Scaffold,
            // over them.
            child: ScaffoldMessenger(child: children[i]),
          ),
        ),
    ],
  );
}

/// Scaffold with the bottom navigation bar around every signed-in screen.
class AppShell extends ConsumerWidget {
  const AppShell({super.key, required this.navigationShell});

  final StatefulNavigationShell navigationShell;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final role = ref.watch(authProvider).user?.role ?? UserRole.unknown;
    final tabs = tabsFor(role);
    final current = navigationShell.currentIndex;

    return Scaffold(
      body: navigationShell,
      bottomNavigationBar: NavigationBar(
        selectedIndex: selectedTabIndex(tabs, current),
        onDestinationSelected: (i) {
          final branch = shellTabs.indexOf(tabs[i]);
          // The open tab tapped again goes back to its first screen.
          navigationShell.goBranch(branch, initialLocation: branch == current);
        },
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
