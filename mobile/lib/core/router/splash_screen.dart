import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../auth/auth_notifier.dart';
import '../auth/auth_state.dart';
import '../widgets/async_state_view.dart';
import '../widgets/flow_logo.dart';

/// Shown while the saved token is checked; offers «Повторить» if that failed.
class SplashScreen extends ConsumerWidget {
  const SplashScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final auth = ref.watch(authProvider);
    return Scaffold(
      body: SafeArea(
        child: Column(
          children: [
            const SizedBox(height: 48),
            const Center(child: FlowLogo()),
            Expanded(
              child: switch (auth) {
                AuthRestoreFailed(:final message) => ErrorView(
                  message: message,
                  onRetry: () =>
                      ref.read(authProvider.notifier).restoreSession(),
                ),
                _ => const Center(child: CircularProgressIndicator()),
              },
            ),
          ],
        ),
      ),
    );
  }
}
