import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';

import '../application/community_providers.dart';

/// Calls [poll] every [communityPollInterval], but only while the screen can
/// be seen.
///
/// A screen stays alive in a hidden tab and under a route pushed over it;
/// there its tickers are off ([TickerMode]). Then the timer stops, so a
/// hidden chat does not ask the server every few seconds. When the screen is
/// shown again, [poll] runs at once (to catch up on what came meanwhile) and
/// the timer starts again.
mixin VisiblePolling<T extends StatefulWidget> on State<T> {
  Timer? _timer;
  ValueListenable<TickerModeData>? _shown;

  /// One request for the news; called only while the screen is shown.
  void poll();

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final shown = TickerMode.getValuesNotifier(context);
    if (identical(shown, _shown)) return;
    _shown?.removeListener(_onShownChanged);
    _shown = shown..addListener(_onShownChanged);
    // The screen has just loaded its data: no catch-up needed yet.
    if (shown.value.enabled) _start();
  }

  void _onShownChanged() {
    if (_shown!.value.enabled) {
      if (_timer != null) return;
      // Called while the framework is building: ask after the build.
      scheduleMicrotask(() {
        if (mounted) poll();
      });
      _start();
    } else {
      _timer?.cancel();
      _timer = null;
    }
  }

  void _start() {
    _timer ??= Timer.periodic(communityPollInterval, (_) {
      if (mounted) poll();
    });
  }

  @override
  void dispose() {
    _timer?.cancel();
    _shown?.removeListener(_onShownChanged);
    super.dispose();
  }
}
