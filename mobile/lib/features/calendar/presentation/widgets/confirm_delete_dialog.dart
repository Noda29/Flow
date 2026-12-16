import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';

/// The «Удалить» button of the dialog.
const Key confirmDeleteButton = Key('calendar.confirmDelete');

/// Asks whether to delete; true only when the student confirms.
Future<bool> confirmDelete(
  BuildContext context, {
  required String title,
  required String message,
}) async {
  final confirmed = await showDialog<bool>(
    context: context,
    builder: (dialog) => AlertDialog(
      title: Text(title),
      content: Text(message),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(dialog).pop(false),
          child: const Text('Отмена'),
        ),
        TextButton(
          key: confirmDeleteButton,
          style: TextButton.styleFrom(foregroundColor: AppColors.danger),
          onPressed: () => Navigator.of(dialog).pop(true),
          child: const Text('Удалить'),
        ),
      ],
    ),
  );
  return confirmed ?? false;
}
