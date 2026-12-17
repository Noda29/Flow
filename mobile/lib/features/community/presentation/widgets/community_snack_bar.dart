import 'package:material_ui/material_ui.dart';

/// Shows [text] in a SnackBar, replacing the one still on screen (so two
/// messages in a row do not queue up).
void showCommunityMessage(ScaffoldMessengerState messenger, String text) {
  messenger
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(text)));
}
