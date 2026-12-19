import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/tasks_providers.dart';
import '../../data/models/submission.dart';
import 'task_snack_bar.dart';

/// Opens «Сдать на проверку»: a link to the work and a comment for the
/// teacher, both optional.
///
/// On the root navigator, above the tab bar, like the «Новая задача» sheet.
Future<void> showSubmitWorkSheet(
  BuildContext context, {
  required int taskId,
  required String title,
}) => showModalBottomSheet<void>(
  context: context,
  useRootNavigator: true,
  isScrollControlled: true,
  useSafeArea: true,
  backgroundColor: AppColors.surface,
  shape: const RoundedRectangleBorder(
    borderRadius: BorderRadius.vertical(top: Radius.circular(AppRadii.card)),
  ),
  builder: (_) => SubmitWorkSheet(taskId: taskId, title: title),
);

/// Hands the work in with an optional link and comment. On success the sheet
/// closes, the task and the lists reload and a SnackBar confirms; a refusal
/// of the server (a bad link) stays in the sheet.
class SubmitWorkSheet extends ConsumerStatefulWidget {
  const SubmitWorkSheet({super.key, required this.taskId, required this.title});

  static const Key linkField = Key('submitWork.link');
  static const Key commentField = Key('submitWork.comment');
  static const Key submitButton = Key('submitWork.submit');

  final int taskId;
  final String title;

  @override
  ConsumerState<SubmitWorkSheet> createState() => _SubmitWorkSheetState();
}

class _SubmitWorkSheetState extends ConsumerState<SubmitWorkSheet> {
  final GlobalKey<FormState> _formKey = GlobalKey<FormState>();
  final TextEditingController _link = TextEditingController();
  final TextEditingController _comment = TextEditingController();
  bool _submitting = false;
  String? _error;

  @override
  void dispose() {
    _link.dispose();
    _comment.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    final messenger = ScaffoldMessenger.of(context);
    final navigator = Navigator.of(context);
    setState(() {
      _submitting = true;
      _error = null;
    });
    try {
      await ref
          .read(taskActionsProvider)
          .advance(
            widget.taskId,
            submission: Submission.fromInput(_link.text, _comment.text),
          );
      navigator.pop();
      showTaskMessage(messenger, 'Задача сдана на проверку');
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _submitting = false;
        _error = ApiException.messageOf(
          error,
          fallback: 'Не удалось сдать работу',
        );
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Padding(
      padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(context).bottom),
      child: SingleChildScrollView(
        padding: const EdgeInsets.fromLTRB(16, 20, 16, 16),
        child: Form(
          key: _formKey,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            mainAxisSize: MainAxisSize.min,
            children: [
              Text('Сдать на проверку', style: text.titleLarge),
              const SizedBox(height: 4),
              Text(
                widget.title,
                style: text.bodyMedium?.copyWith(
                  color: AppColors.mutedForeground,
                ),
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
              ),
              const SizedBox(height: 16),
              TextFormField(
                key: SubmitWorkSheet.linkField,
                controller: _link,
                enabled: !_submitting,
                keyboardType: TextInputType.url,
                autocorrect: false,
                textInputAction: TextInputAction.next,
                maxLength: Submission.linkMaxLength,
                decoration: const InputDecoration(
                  labelText: 'Ссылка на работу',
                  hintText: 'https://…',
                  helperText: 'Необязательно: GitHub, Google Диск, документ',
                  counterText: '',
                ),
                validator: (value) {
                  final link = (value ?? '').trim();
                  return link.isEmpty || isWebLink(link)
                      ? null
                      : 'Ссылка должна начинаться с https:// или http://';
                },
              ),
              const SizedBox(height: 12),
              TextFormField(
                key: SubmitWorkSheet.commentField,
                controller: _comment,
                enabled: !_submitting,
                minLines: 2,
                maxLines: 5,
                maxLength: Submission.commentMaxLength,
                decoration: const InputDecoration(
                  labelText: 'Комментарий для преподавателя',
                  counterText: '',
                ),
              ),
              if (_error != null) ...[
                const SizedBox(height: 12),
                Semantics(
                  liveRegion: true,
                  child: Text(
                    _error!,
                    style: text.bodySmall?.copyWith(color: AppColors.danger),
                  ),
                ),
              ],
              const SizedBox(height: 16),
              Row(
                children: [
                  Expanded(
                    child: FlowButton(
                      key: SubmitWorkSheet.submitButton,
                      label: 'Сдать',
                      loading: _submitting,
                      expand: true,
                      onPressed: _submit,
                    ),
                  ),
                  const SizedBox(width: 8),
                  FlowButton(
                    label: 'Отмена',
                    variant: FlowButtonVariant.ghost,
                    onPressed: _submitting
                        ? null
                        : () => Navigator.of(context).pop(),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
