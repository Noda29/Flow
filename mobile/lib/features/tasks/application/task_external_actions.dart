import 'dart:convert';

import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:share_plus/share_plus.dart';
import 'package:url_launcher/url_launcher.dart';

import '../data/task_ics.dart';

/// What leaves the app from a task card: a link to the browser and a `.ics`
/// file to the calendar. A class behind a provider so tests do not touch the
/// platform.
class TaskExternalActions {
  const TaskExternalActions();

  /// Opens [uri] in the browser. False when nothing could open it.
  /// `canLaunchUrl` is not used: on Android 11+ it needs `<queries>` in the
  /// manifest, while `launchUrl` works without it.
  Future<bool> openLink(Uri uri) async {
    try {
      return await launchUrl(uri, mode: LaunchMode.externalApplication);
    } catch (_) {
      return false;
    }
  }

  /// Fallback of [openLink]: puts the address on the clipboard.
  Future<void> copyLink(Uri uri) =>
      Clipboard.setData(ClipboardData(text: uri.toString()));

  /// Hands the `.ics` text to the system share sheet (calendar apps import it).
  Future<void> shareIcs(String content, {required String subject}) async {
    final bytes = Uint8List.fromList(utf8.encode(content));
    await SharePlus.instance.share(
      ShareParams(
        files: [XFile.fromData(bytes, mimeType: TaskIcs.mimeType)],
        fileNameOverrides: [TaskIcs.fileName],
        subject: subject,
      ),
    );
  }
}

final taskExternalActionsProvider = Provider<TaskExternalActions>(
  (ref) => const TaskExternalActions(),
);
