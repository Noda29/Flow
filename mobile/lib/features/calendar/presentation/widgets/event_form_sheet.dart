import 'dart:math' as math;

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/calendar_providers.dart';
import '../../data/calendar_api.dart';
import '../../data/models/calendar_item.dart';
import '../../data/models/event_input.dart';
import '../calendar_format.dart';

/// Opens the form of a personal event: a new one, or [editing] to change one.
/// Returns the start of the saved event, null when the student gave up.
Future<DateTime?> showEventFormSheet(
  BuildContext context, {
  required DateTime initialStart,
  CalendarItem? editing,
}) => showModalBottomSheet<DateTime>(
  context: context,
  isScrollControlled: true,
  useSafeArea: true,
  backgroundColor: AppColors.surface,
  shape: const RoundedRectangleBorder(
    borderRadius: BorderRadius.vertical(top: Radius.circular(AppRadii.card)),
  ),
  builder: (_) => EventFormSheet(initialStart: initialStart, editing: editing),
);

/// Title (required), description (optional), start and end. On success the
/// sheet closes with the start of the event.
class EventFormSheet extends ConsumerStatefulWidget {
  const EventFormSheet({super.key, required this.initialStart, this.editing});

  static const Key titleField = Key('eventForm.title');
  static const Key descriptionField = Key('eventForm.description');
  static const Key startField = Key('eventForm.start');
  static const Key endField = Key('eventForm.end');
  static const Key submitButton = Key('eventForm.submit');

  /// Where a new event starts; an event that is changed keeps its own time.
  final DateTime initialStart;
  final CalendarItem? editing;

  @override
  ConsumerState<EventFormSheet> createState() => _EventFormSheetState();
}

class _EventFormSheetState extends ConsumerState<EventFormSheet> {
  static const Set<String> _inputFields = {'title', 'description'};
  static const Duration _defaultLength = Duration(hours: 1);

  final GlobalKey<FormState> _formKey = GlobalKey<FormState>();
  late final TextEditingController _title = TextEditingController(
    text: widget.editing?.title,
  );
  late final TextEditingController _description = TextEditingController(
    text: widget.editing?.description,
  );
  late DateTime _start;
  late DateTime _end;
  bool _submitting = false;
  String? _error;
  Map<String, String> _fieldErrors = const {};

  @override
  void initState() {
    super.initState();
    final editing = widget.editing;
    _start = editing?.startsAt ?? widget.initialStart;
    _end = editing?.endsAt ?? _start.add(_defaultLength);
  }

  @override
  void dispose() {
    _title.dispose();
    _description.dispose();
    super.dispose();
  }

  /// The server takes an end that is not before the start.
  String? get _rangeError =>
      _end.isBefore(_start) ? 'Конец не может быть раньше начала' : null;

  /// A date, then a time. Null when the student gave up on either.
  Future<DateTime?> _pick(DateTime initial) async {
    final year = math.min(initial.year, widget.initialStart.year);
    final date = await showDatePicker(
      context: context,
      initialDate: initial,
      firstDate: DateTime(year - 1),
      lastDate: DateTime(math.max(initial.year, widget.initialStart.year) + 5),
    );
    if (date == null || !mounted) return null;
    final time = await showTimePicker(
      context: context,
      initialTime: TimeOfDay.fromDateTime(initial),
    );
    if (time == null || !mounted) return null;
    return DateTime(date.year, date.month, date.day, time.hour, time.minute);
  }

  Future<void> _pickStart() async {
    final picked = await _pick(_start);
    if (picked == null) return;
    setState(() {
      // The event keeps its length when its start moves.
      final length = _end.difference(_start);
      _start = picked;
      _end = picked.add(length.isNegative ? _defaultLength : length);
    });
  }

  Future<void> _pickEnd() async {
    final picked = await _pick(_end);
    if (picked == null) return;
    setState(() => _end = picked);
  }

  Future<void> _submit() async {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    if (_rangeError != null) return;
    final navigator = Navigator.of(context);
    final description = _description.text.trim();
    final input = EventInput(
      title: _title.text.trim(),
      description: description.isEmpty ? null : description,
      startsAt: _start,
      endsAt: _end,
    );
    final editing = widget.editing;
    setState(() {
      _submitting = true;
      _error = null;
      _fieldErrors = const {};
    });
    try {
      final actions = ref.read(calendarActionsProvider);
      if (editing == null) {
        await actions.create(input);
      } else {
        await actions.update(editing.sourceId, input);
      }
      navigator.pop(_start);
    } on ApiException catch (error) {
      if (!mounted) return;
      // Errors of the title and the description go under their inputs;
      // anything else (no fields, or a field such as the time) goes into one
      // line above the buttons.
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
        _error = 'Не удалось сохранить событие';
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final editing = widget.editing != null;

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
              Text(
                editing ? 'Изменить событие' : 'Новое событие',
                style: text.titleLarge,
              ),
              const SizedBox(height: 16),
              TextFormField(
                key: EventFormSheet.titleField,
                controller: _title,
                enabled: !_submitting,
                autofocus: !editing,
                maxLength: CalendarApi.titleMaxLength,
                textCapitalization: TextCapitalization.sentences,
                decoration: InputDecoration(
                  labelText: 'Название',
                  counterText: '',
                  errorText: _fieldErrors['title'],
                ),
                onChanged: (_) {
                  if (_fieldErrors.containsKey('title')) {
                    setState(
                      () => _fieldErrors = {..._fieldErrors}..remove('title'),
                    );
                  }
                },
                validator: (value) =>
                    (value ?? '').trim().isEmpty ? 'Введите название' : null,
              ),
              const SizedBox(height: 12),
              TextFormField(
                key: EventFormSheet.descriptionField,
                controller: _description,
                enabled: !_submitting,
                minLines: 3,
                maxLines: 6,
                maxLength: CalendarApi.descriptionMaxLength,
                keyboardType: TextInputType.multiline,
                textCapitalization: TextCapitalization.sentences,
                decoration: InputDecoration(
                  labelText: 'Описание',
                  errorText: _fieldErrors['description'],
                ),
                onChanged: (_) {
                  if (_fieldErrors.containsKey('description')) {
                    setState(
                      () =>
                          _fieldErrors = {..._fieldErrors}
                            ..remove('description'),
                    );
                  }
                },
              ),
              const SizedBox(height: 12),
              _DateTimeField(
                key: EventFormSheet.startField,
                label: 'Начало',
                value: _start,
                onTap: _submitting ? null : _pickStart,
              ),
              const SizedBox(height: 12),
              _DateTimeField(
                key: EventFormSheet.endField,
                label: 'Конец',
                value: _end,
                errorText: _rangeError,
                onTap: _submitting ? null : _pickEnd,
              ),
              if (_error != null) ...[
                const SizedBox(height: 8),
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
                      key: EventFormSheet.submitButton,
                      label: 'Сохранить',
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

/// A field that shows a moment and opens the pickers when tapped.
class _DateTimeField extends StatelessWidget {
  const _DateTimeField({
    super.key,
    required this.label,
    required this.value,
    required this.onTap,
    this.errorText,
  });

  final String label;
  final DateTime value;
  final VoidCallback? onTap;
  final String? errorText;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      label: '$label: ${formatDateTime(value)}',
      excludeSemantics: true,
      onTap: onTap,
      child: InkWell(
        onTap: onTap,
        borderRadius: AppRadii.controlRadius,
        child: InputDecorator(
          decoration: InputDecoration(
            labelText: label,
            errorText: errorText,
            suffixIcon: const Icon(Icons.edit_calendar_outlined),
          ),
          child: Text(formatDateTime(value)),
        ),
      ),
    );
  }
}
