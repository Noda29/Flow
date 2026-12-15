import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import 'core/auth/auth_notifier.dart';
import 'core/router/app_router.dart';
import 'core/theme/app_theme.dart';
import 'core/widgets/flow_background.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  // Russian month and weekday names for DateFormat (`DateFormat.MMMMd()`).
  Intl.defaultLocale = 'ru';
  await initializeDateFormatting('ru');
  runApp(const ProviderScope(child: FlowApp()));
}

class FlowApp extends ConsumerStatefulWidget {
  const FlowApp({super.key, this.useGoogleFonts = true});

  /// False in widget tests (no network to download Manrope).
  final bool useGoogleFonts;

  @override
  ConsumerState<FlowApp> createState() => _FlowAppState();
}

class _FlowAppState extends ConsumerState<FlowApp> {
  @override
  void initState() {
    super.initState();
    // Check the saved token once; the router shows /splash meanwhile.
    Future.microtask(() => ref.read(authProvider.notifier).restoreSession());
  }

  @override
  Widget build(BuildContext context) {
    return MaterialApp.router(
      title: 'FLOW',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.light(useGoogleFonts: widget.useGoogleFonts),
      routerConfig: ref.watch(appRouterProvider),
      locale: const Locale('ru'),
      supportedLocales: const [Locale('ru'), Locale('en')],
      localizationsDelegates: GlobalMaterialLocalizations.delegates,
      builder: (context, child) =>
          FlowBackground(child: child ?? const SizedBox.shrink()),
    );
  }
}
