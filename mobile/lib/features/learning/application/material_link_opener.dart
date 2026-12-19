import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:url_launcher/url_launcher.dart';

/// Opens a course material in the browser. A class behind a provider so
/// widget tests do not touch the platform.
class MaterialLinkOpener {
  const MaterialLinkOpener();

  /// True when [url] is an absolute `http(s)` address that a browser opened.
  /// `canLaunchUrl` is not used: on Android 11+ it may answer «no» even when a
  /// browser is installed, while `launchUrl` itself works.
  Future<bool> open(String url) async {
    final uri = Uri.tryParse(url.trim());
    if (uri == null ||
        (uri.scheme != 'http' && uri.scheme != 'https') ||
        uri.host.isEmpty) {
      return false;
    }
    try {
      return await launchUrl(uri, mode: LaunchMode.externalApplication);
    } catch (_) {
      return false;
    }
  }
}

final materialLinkOpenerProvider = Provider<MaterialLinkOpener>(
  (ref) => const MaterialLinkOpener(),
);
