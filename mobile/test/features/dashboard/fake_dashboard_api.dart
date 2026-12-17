import 'dart:async';

import 'package:flow_mobile/features/dashboard/data/dashboard_api.dart';
import 'package:flow_mobile/features/dashboard/data/models/dashboard.dart';

/// DashboardApi without HTTP. [result] is a [Dashboard], an error to throw,
/// or a [Completer] whose future is returned (to keep the screen loading).
class FakeDashboardApi implements DashboardApi {
  FakeDashboardApi(this.result);

  Object result;
  int calls = 0;

  @override
  Future<Dashboard> load() {
    calls++;
    final r = result;
    if (r is Completer<Dashboard>) return r.future;
    if (r is Dashboard) return Future.value(r);
    return Future.error(r);
  }
}
