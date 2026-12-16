import 'package:material_ui/material_ui.dart';

/// Shows [text] in a SnackBar at once. A message still on screen from the
/// previous action is replaced instead of making the new one wait: a teacher
/// who accepts five works in a row would otherwise see each confirmation
/// only after the 4 seconds of the one before it.
void showTaskMessage(ScaffoldMessengerState messenger, String text) {
  messenger
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(text)));
}
