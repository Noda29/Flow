import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../application/notes_providers.dart';

/// «Поиск по заметкам». The list is asked only after a pause in typing, so
/// each keystroke does not become a request; the keyboard's search key and
/// the clear button apply the text at once.
class NotesSearchField extends ConsumerStatefulWidget {
  const NotesSearchField({super.key});

  static const Key fieldKey = Key('notes.search');
  static const Key clearKey = Key('notes.search.clear');
  static const Duration pause = Duration(milliseconds: 300);

  /// The backend accepts a search text of up to 100 characters.
  static const int maxLength = 100;

  @override
  ConsumerState<NotesSearchField> createState() => _NotesSearchFieldState();
}

class _NotesSearchFieldState extends ConsumerState<NotesSearchField> {
  final TextEditingController _controller = TextEditingController();
  Timer? _timer;

  void _apply(String text) =>
      ref.read(notesFilterProvider.notifier).setSearch(text);

  void _onChanged(String text) {
    _timer?.cancel();
    _timer = Timer(NotesSearchField.pause, () => _apply(text));
    setState(() {}); // shows or hides the clear button
  }

  void _applyNow(String text) {
    _timer?.cancel();
    _apply(text);
  }

  void _clear() {
    _controller.clear();
    _applyNow('');
    setState(() {});
  }

  @override
  void dispose() {
    _timer?.cancel();
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 4, 16, 8),
      child: TextField(
        key: NotesSearchField.fieldKey,
        controller: _controller,
        maxLength: NotesSearchField.maxLength,
        textInputAction: TextInputAction.search,
        onChanged: _onChanged,
        onSubmitted: _applyNow,
        decoration: InputDecoration(
          hintText: 'Поиск по заметкам',
          counterText: '',
          isDense: true,
          prefixIcon: const Icon(Icons.search),
          suffixIcon: _controller.text.isEmpty
              ? null
              : IconButton(
                  key: NotesSearchField.clearKey,
                  tooltip: 'Очистить поиск',
                  icon: const Icon(Icons.close),
                  onPressed: _clear,
                ),
        ),
      ),
    );
  }
}
