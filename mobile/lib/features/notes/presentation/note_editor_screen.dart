import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/widgets/async_state_view.dart';
import '../../../core/widgets/flow_badge.dart';
import '../../../core/widgets/flow_button.dart';
import '../application/notes_providers.dart';
import '../data/models/note.dart';
import '../data/models/note_draft.dart';
import '../data/models/note_tags.dart';
import 'widgets/note_snack_bar.dart';

/// «Новая заметка» (no [noteId]) or the editor of an existing note, which is
/// loaded first. Opened from the list with `Navigator.of(context).push(...)`.
class NoteEditorScreen extends ConsumerWidget {
  const NoteEditorScreen({super.key, this.noteId});

  final int? noteId;

  static Route<void> route({int? noteId}) =>
      MaterialPageRoute<void>(builder: (_) => NoteEditorScreen(noteId: noteId));

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final id = noteId;
    return Scaffold(
      appBar: AppBar(
        title: Text(id == null ? 'Новая заметка' : 'Редактирование'),
      ),
      body: id == null
          ? const NoteForm(initial: NoteDraft(title: ''))
          : AsyncStateView<Note>(
              value: ref.watch(noteProvider(id)),
              onRetry: () => ref.invalidate(noteProvider(id)),
              data: (note) => NoteForm(noteId: id, initial: note.toDraft()),
            ),
    );
  }
}

/// The form of a note: title (required), text, tags and the pin.
///
/// [initial] is what the form starts with. `PUT` replaces the whole note, so
/// saving always sends the pin and the tags (and the course of the note) along
/// with the text: an edited note keeps them.
class NoteForm extends ConsumerStatefulWidget {
  const NoteForm({super.key, required this.initial, this.noteId});

  static const Key titleField = Key('noteEditor.title');
  static const Key contentField = Key('noteEditor.content');
  static const Key tagsField = Key('noteEditor.tags');
  static const Key pinSwitch = Key('noteEditor.pin');
  static const Key saveButton = Key('noteEditor.save');
  static const Key deleteButton = Key('noteEditor.delete');
  static const Key confirmDeleteButton = Key('noteEditor.confirmDelete');

  final NoteDraft initial;

  /// Null for a new note.
  final int? noteId;

  @override
  ConsumerState<NoteForm> createState() => _NoteFormState();
}

class _NoteFormState extends ConsumerState<NoteForm> {
  final GlobalKey<FormState> _formKey = GlobalKey<FormState>();
  late final TextEditingController _title = TextEditingController(
    text: widget.initial.title,
  );
  late final TextEditingController _content = TextEditingController(
    text: widget.initial.content,
  );
  late final TextEditingController _tags = TextEditingController(
    text: widget.initial.tags.join(', '),
  );
  late bool _pinned = widget.initial.pinned;
  bool _saving = false;
  bool _deleting = false;
  String? _error;
  Map<String, String> _fieldErrors = const {};

  bool get _busy => _saving || _deleting;

  @override
  void dispose() {
    _title.dispose();
    _content.dispose();
    _tags.dispose();
    super.dispose();
  }

  /// Fields that have an input of their own; the server's error for any other
  /// field is shown as one line above the buttons.
  static bool _hasInput(String field) =>
      field == 'title' ||
      field == 'content' ||
      field == 'tags' ||
      field.startsWith('tags[');

  /// The server's error for the tags: the whole list or one of the tags.
  String? get _tagsServerError {
    for (final entry in _fieldErrors.entries) {
      if (entry.key == 'tags' || entry.key.startsWith('tags[')) {
        return entry.value;
      }
    }
    return null;
  }

  Future<void> _save() async {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    final messenger = ScaffoldMessenger.of(context);
    final navigator = Navigator.of(context);
    final id = widget.noteId;
    final draft = widget.initial.copyWith(
      title: _title.text,
      content: _content.text,
      pinned: _pinned,
      tags: NoteTags.parse(_tags.text),
    );
    setState(() {
      _saving = true;
      _error = null;
      _fieldErrors = const {};
    });
    try {
      final actions = ref.read(noteActionsProvider);
      if (id == null) {
        await actions.create(draft);
      } else {
        await actions.update(id, draft);
      }
      navigator.pop();
      showNoteMessage(
        messenger,
        id == null ? 'Заметка создана' : 'Заметка сохранена',
      );
    } on ApiException catch (error) {
      if (!mounted) return;
      final underInputs =
          error.fieldErrors.isNotEmpty &&
          error.fieldErrors.keys.every(_hasInput);
      setState(() {
        _saving = false;
        _fieldErrors = error.fieldErrors;
        _error = underInputs ? null : error.message;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _saving = false;
        _error = 'Не удалось сохранить заметку';
      });
    }
  }

  Future<void> _delete() async {
    final id = widget.noteId;
    if (id == null) return;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialog) => AlertDialog(
        title: const Text('Удалить заметку?'),
        content: Text(
          'Заметка «${widget.initial.title}» будет удалена без возможности '
          'восстановления.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialog).pop(false),
            child: const Text('Отмена'),
          ),
          TextButton(
            key: NoteForm.confirmDeleteButton,
            style: TextButton.styleFrom(foregroundColor: AppColors.danger),
            onPressed: () => Navigator.of(dialog).pop(true),
            child: const Text('Удалить'),
          ),
        ],
      ),
    );
    if (confirmed != true || !mounted) return;
    final messenger = ScaffoldMessenger.of(context);
    final navigator = Navigator.of(context);
    setState(() {
      _deleting = true;
      _error = null;
    });
    try {
      await ref.read(noteActionsProvider).delete(id);
      navigator.pop();
      showNoteMessage(messenger, 'Заметка удалена');
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _deleting = false;
        _error = ApiException.messageOf(
          error,
          fallback: 'Не удалось удалить заметку',
        );
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final tags = NoteTags.parse(_tags.text);

    return Form(
      key: _formKey,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
        keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
        children: [
          TextFormField(
            key: NoteForm.titleField,
            controller: _title,
            enabled: !_busy,
            textInputAction: TextInputAction.next,
            textCapitalization: TextCapitalization.sentences,
            maxLength: NoteDraft.titleMaxLength,
            decoration: InputDecoration(
              labelText: 'Заголовок',
              counterText: '',
              errorText: _fieldErrors['title'],
            ),
            validator: (value) =>
                (value ?? '').trim().isEmpty ? 'Введите заголовок' : null,
          ),
          const SizedBox(height: 12),
          TextFormField(
            key: NoteForm.contentField,
            controller: _content,
            enabled: !_busy,
            keyboardType: TextInputType.multiline,
            textCapitalization: TextCapitalization.sentences,
            minLines: 6,
            maxLines: 12,
            maxLength: NoteDraft.contentMaxLength,
            decoration: InputDecoration(
              labelText: 'Текст',
              hintText: 'Запиши мысль, пока не забыл…',
              alignLabelWithHint: true,
              counterText: '',
              errorText: _fieldErrors['content'],
            ),
          ),
          const SizedBox(height: 12),
          TextFormField(
            key: NoteForm.tagsField,
            controller: _tags,
            enabled: !_busy,
            textInputAction: TextInputAction.done,
            autovalidateMode: AutovalidateMode.onUserInteraction,
            onChanged: (_) => setState(() {}),
            decoration: InputDecoration(
              labelText: 'Теги',
              helperText: 'Через запятую, до ${NoteTags.maxCount}',
              hintText: 'диплом, идеи',
              errorText: _tagsServerError,
            ),
            validator: (value) =>
                NoteTags.problemWith(NoteTags.parse(value ?? '')),
          ),
          if (tags.isNotEmpty)
            Padding(
              padding: const EdgeInsets.only(top: 8),
              child: Wrap(
                spacing: 6,
                runSpacing: 6,
                children: [for (final tag in tags) FlowBadge(label: '#$tag')],
              ),
            ),
          const SizedBox(height: 4),
          SwitchListTile(
            key: NoteForm.pinSwitch,
            contentPadding: EdgeInsets.zero,
            secondary: const Icon(Icons.push_pin_outlined),
            title: const Text('Закрепить заметку'),
            value: _pinned,
            onChanged: _busy
                ? null
                : (value) => setState(() => _pinned = value),
          ),
          if (_error != null) ...[
            const SizedBox(height: 4),
            Semantics(
              liveRegion: true,
              child: Text(
                _error!,
                style: text.bodySmall?.copyWith(color: AppColors.danger),
              ),
            ),
          ],
          const SizedBox(height: 16),
          FlowButton(
            key: NoteForm.saveButton,
            label: 'Сохранить',
            loading: _saving,
            expand: true,
            onPressed: _busy ? null : _save,
          ),
          if (widget.noteId != null) ...[
            const SizedBox(height: 12),
            FlowButton(
              key: NoteForm.deleteButton,
              label: 'Удалить заметку',
              icon: Icons.delete_outline,
              variant: FlowButtonVariant.outline,
              loading: _deleting,
              expand: true,
              onPressed: _busy ? null : _delete,
            ),
          ],
        ],
      ),
    );
  }
}
