import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/async_state_view.dart';
import '../application/notes_providers.dart';
import 'note_editor_screen.dart';
import 'widgets/load_more_footer.dart';
import 'widgets/note_tag_bar.dart';
import 'widgets/note_tile.dart';
import 'widgets/notes_search_field.dart';

/// «Заметки»: search, a filter by tag, the notes (pinned first, then the
/// recently edited) in pages of 20, pull to refresh and «Новая заметка» in the
/// app bar. Tapping a note opens the editor.
class NotesScreen extends ConsumerWidget {
  const NotesScreen({super.key});

  static const Key createButton = Key('notes.create');

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final filter = ref.watch(notesFilterProvider);

    return Scaffold(
      appBar: AppBar(
        title: const Text('Заметки'),
        actions: [
          IconButton(
            key: createButton,
            tooltip: 'Новая заметка',
            icon: const Icon(Icons.add_circle_outline),
            onPressed: () => _openEditor(context),
          ),
          const SizedBox(width: 4),
        ],
      ),
      body: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          const NotesSearchField(),
          const NoteTagBar(),
          Expanded(child: _NotesBody(filter: filter)),
        ],
      ),
    );
  }
}

class _NotesBody extends ConsumerWidget {
  const _NotesBody({required this.filter});

  final NotesFilter filter;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final value = ref.watch(notesListProvider(filter));
    final filtered = filter.search.isNotEmpty || filter.tag != null;

    return AsyncStateView<NotesPage>(
      value: value,
      isEmpty: (page) => page.items.isEmpty,
      emptyTitle: filtered ? 'Ничего не найдено' : 'Заметок пока нет',
      emptyMessage: filtered
          ? 'Попробуйте другой запрос или тег.'
          : 'Запишите первую мысль, пока не забыли.',
      emptyIcon: Icons.lightbulb_outline,
      onRetry: () => ref.invalidate(notesListProvider(filter)),
      data: (page) => RefreshIndicator(
        onRefresh: () async {
          ref
            ..invalidate(notesListProvider(filter))
            ..invalidate(noteTagsProvider);
          try {
            await ref.read(notesListProvider(filter).future);
          } catch (_) {
            // The error state is shown by the list itself.
          }
        },
        child: ListView.separated(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.fromLTRB(16, 0, 16, 24),
          itemCount: page.items.length + 1,
          separatorBuilder: (_, _) => const SizedBox(height: 12),
          itemBuilder: (context, index) {
            if (index == page.items.length) {
              return LoadMoreFooter(
                page: page,
                onLoad: () =>
                    ref.read(notesListProvider(filter).notifier).loadMore(),
              );
            }
            final note = page.items[index];
            return NoteTile(
              key: ValueKey('note.${note.id}'),
              note: note,
              onOpen: () => _openEditor(context, noteId: note.id),
            );
          },
        ),
      ),
    );
  }
}

/// Opens the editor of the note [noteId], or of a new note. The search field
/// lets the focus go first: back on the list, the route would give the focus
/// to it again, and the keyboard would come up over the list.
Future<void> _openEditor(BuildContext context, {int? noteId}) {
  FocusManager.instance.primaryFocus?.unfocus();
  return Navigator.of(context).push(NoteEditorScreen.route(noteId: noteId));
}
