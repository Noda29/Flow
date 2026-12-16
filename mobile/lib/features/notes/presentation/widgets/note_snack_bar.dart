import 'package:material_ui/material_ui.dart';

/// Shows [text] in a SnackBar at once. A message still on screen from the
/// previous action is replaced instead of making the new one wait.
void showNoteMessage(ScaffoldMessengerState messenger, String text) {
  messenger
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(text)));
}
