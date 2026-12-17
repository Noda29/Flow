import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/tasks_providers.dart';
import '../../data/models/new_personal_task.dart';
import '../task_format.dart';
import 'task_snack_bar.dart';

/// Opens the «Новая задача» form (a personal task of the student).
///
/// On the root navigator, above the tab bar: a sheet on the shell's own
/// navigator would stay on top of the next tab after a tab switch.
Future<void> showCreateTaskSheet(BuildContext context) =>
    showModalBottomSheet<void>(
      context: context,
      useRootNavigator: true,
      isScrollControlled: true,
      useSafeArea: true,
      backgroundColor: AppColors.surface,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(
          top: Radius.circular(AppRadii.card),
        ),
      ),
      builder: (_) => const CreateTaskSheet(),
    );

/// Title (required), description and deadline (both optional). On success
/// the sheet closes, the list reloads and a SnackBar confirms.
class CreateTaskSheet extends ConsumerStatefulWidget {
  const CreateTaskSheet({super.key});

  static const Key titleField = Key('createTask.title');
  static const Key descriptionField = Key('createTask.description');
  static const Key deadlineButton = Key('createTask.deadline');
  static const Key clearDeadlineButton = Key('createTask.clearDeadline');
  static const Key submitButton = Key('createTask.submit');

  @override
  ConsumerState<CreateTaskSheet> createState() => _CreateTaskSheetState();
}

class _CreateTaskSheetState extends ConsumerState<CreateTaskSheet> {
  static const Set<String> _inputFields = {'title', 'description'};

  final GlobalKey<FormState> _formKey = GlobalKey<FormState>();
  final TextEditingController _title = TextEditingController();
  final TextEditingController _description = TextEditingController();
  DateTime? _deadline;
  bool _submitting = false;
  String? _error;
  Map<String, String> _fieldErrors = const {};

  @override
  void dispose() {
    _title.dispose();
    _description.dispose();
    super.dispose();
  }

  Future<void> _pickDeadline() async {
    // A closed picker gives the focus back to the field that had it, and the
    // keyboard would come up over the form again: the field lets it go first.
    FocusManager.instance.primaryFocus?.unfocus();
    final now = DateTime.now();
    final today = DateTime(now.year, now.month, now.day);
    final date = await showDatePicker(
      context: context,
      initialDate: _deadline ?? today.add(const Duration(days: 1)),
      firstDate: today,
      lastDate: DateTime(now.year + 5),
    );
    if (date == null || !mounted) return;
    final time = await showTimePicker(
      context: context,
      initialTime: _deadline == null
          ? const TimeOfDay(hour: 18, minute: 0)
          : TimeOfDay.fromDateTime(_deadline!),
    );
    if (time == null || !mounted) return;
    setState(
      () => _deadline = DateTime(
        date.year,
        date.month,
        date.day,
        time.hour,
        time.minute,
      ),
    );
  }

  Future<void> _submit() async {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    final messenger = ScaffoldMessenger.of(context);
    final navigator = Navigator.of(context);
    final description = _description.text.trim();
    final task = NewPersonalTask(
      title: _title.text.trim(),
      description: description.isEmpty ? null : description,
      deadline: _deadline,
    );
    setState(() {
      _submitting = true;
      _error = null;
      _fieldErrors = const {};
    });
    try {
      await ref.read(taskActionsProvider).createPersonal(task);
      navigator.pop();
      showTaskMessage(messenger, 'Задача создана');
    } on ApiException catch (error) {
      if (!mounted) return;
      // Errors of title/description go under their inputs; anything else
      // (no fields, or a field without an input such as the deadline) goes
      // into one line above the buttons.
      final underInputs =
          error.fieldErrors.isNotEmpty &&
          error.fieldErrors.keys.every(_inputFields.contains);
      setState(() {
        _submitting = false;
        _fieldErrors = error.fieldErrors;
        _error = underInputs ? null : error.message;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _submitting = false;
        _error = 'Не удалось создать задачу';
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final deadline = _deadline;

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
              Text('Новая задача', style: text.titleLarge),
              const SizedBox(height: 16),
              TextFormField(
                key: CreateTaskSheet.titleField,
                controller: _title,
                enabled: !_submitting,
                textInputAction: TextInputAction.next,
                maxLength: NewPersonalTask.titleMaxLength,
                decoration: InputDecoration(
                  labelText: 'Название',
                  hintText: 'Что нужно сделать?',
                  counterText: '',
                  errorText: _fieldErrors['title'],
                ),
                validator: (value) => (value ?? '').trim().isEmpty
                    ? 'Введите название задачи'
                    : null,
              ),
              const SizedBox(height: 12),
              TextFormField(
                key: CreateTaskSheet.descriptionField,
                controller: _description,
                enabled: !_submitting,
                minLines: 2,
                maxLines: 5,
                maxLength: NewPersonalTask.descriptionMaxLength,
                decoration: InputDecoration(
                  labelText: 'Описание',
                  counterText: '',
                  errorText: _fieldErrors['description'],
                ),
              ),
              const SizedBox(height: 12),
              Row(
                children: [
                  Expanded(
                    child: FlowButton(
                      key: CreateTaskSheet.deadlineButton,
                      label: deadline == null
                          ? 'Срок: не задан'
                          : 'Срок: ${formatDayMonthTime(deadline)}',
                      icon: Icons.event_outlined,
                      variant: FlowButtonVariant.outline,
                      expand: true,
                      onPressed: _submitting ? null : _pickDeadline,
                    ),
                  ),
                  if (deadline != null)
                    IconButton(
                      key: CreateTaskSheet.clearDeadlineButton,
                      tooltip: 'Убрать срок',
                      icon: const Icon(Icons.close),
                      onPressed: _submitting
                          ? null
                          : () => setState(() => _deadline = null),
                    ),
                ],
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
                      key: CreateTaskSheet.submitButton,
                      label: 'Создать',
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
