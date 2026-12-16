import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_exception.dart';
import '../data/models/note.dart';
import '../data/models/note_draft.dart';
import '../data/models/note_summary.dart';
import '../data/notes_api.dart';

/// No automatic retry: the screen shows ErrorView with «Повторить» at once
/// (and pull-to-refresh does not hang while Riverpod retries in background).
Duration? _noRetry(int retryCount, Object error) => null;

/// What the list shows: the search text (trimmed; the screen waits for a
/// pause in typing before it sets it) and the tag to keep.
typedef NotesFilter = ({String search, String? tag});

/// Search text and tag of the list. Lives as long as the screen is open.
class NotesFilterNotifier extends Notifier<NotesFilter> {
  @override
  NotesFilter build() => (search: '', tag: null);

  void setSearch(String text) {
    final search = text.trim();
    if (search != state.search) state = (search: search, tag: state.tag);
  }

  /// A tag to keep, or null for «Все».
  void setTag(String? tag) {
    if (tag != state.tag) state = (search: state.search, tag: tag);
  }
}

final notesFilterProvider =
    NotifierProvider.autoDispose<NotesFilterNotifier, NotesFilter>(
      NotesFilterNotifier.new,
    );

/// The loaded part of the list and what is in flight.
class NotesPage {
  const NotesPage({
    required this.items,
    required this.size,
    required this.total,
    this.loadingMore = false,
    this.loadMoreError,
  });

  final List<NoteSummary> items;
  final int size;

  /// Notes on the server for this filter.
  final int total;
  final bool loadingMore;

  /// Error of the last «Показать ещё»; the loaded notes stay on screen.
  final String? loadMoreError;

  bool get hasNext => items.length < total;

  /// Every page before the last one is full, so the notes loaded so far tell
  /// which page comes next.
  int get nextPage => size <= 0 ? 0 : items.length ~/ size;

  NotesPage copyWith({
    List<NoteSummary>? items,
    int? total,
    bool? loadingMore,
    String? loadMoreError,
    bool clearLoadMoreError = false,
  }) => NotesPage(
    items: items ?? this.items,
    size: size,
    total: total ?? this.total,
    loadingMore: loadingMore ?? this.loadingMore,
    loadMoreError: clearLoadMoreError
        ? null
        : (loadMoreError ?? this.loadMoreError),
  );
}

/// The notes of one filter: the first page on build, the next ones on
/// [loadMore]. A reload (refresh, a change of a note) starts from page 0 again;
/// Riverpod 3 makes a new notifier for it and `ref.mounted` of the old one
/// turns false, so a late answer is dropped instead of being mixed in.
class NotesListNotifier extends AsyncNotifier<NotesPage> {
  NotesListNotifier(this.filter);

  final NotesFilter filter;

  Future<NotesPageData> _fetch(int page, int size) async {
    final result = await ref
        .read(notesApiProvider)
        .list(q: filter.search, tag: filter.tag, page: page, size: size);
    return (items: result.items, size: result.size, total: result.total);
  }

  @override
  Future<NotesPage> build() async {
    final first = await _fetch(0, NotesApi.pageSize);
    return NotesPage(
      items: first.items,
      size: first.size > 0 ? first.size : NotesApi.pageSize,
      total: first.total,
    );
  }

  /// Appends the next page («Показать ещё»). A second call while the first is
  /// in flight is ignored; on an error the loaded notes stay.
  Future<void> loadMore() async {
    final current = state.hasValue ? state.requireValue : null;
    if (current == null ||
        state.isLoading ||
        !current.hasNext ||
        current.loadingMore) {
      return;
    }
    state = AsyncData(
      current.copyWith(loadingMore: true, clearLoadMoreError: true),
    );
    try {
      final next = await _fetch(current.nextPage, current.size);
      if (!ref.mounted) return;
      final latest = state.hasValue ? state.requireValue : current;
      // A note edited meanwhile moved to the top and shifted the pages.
      final known = {for (final note in latest.items) note.id};
      state = AsyncData(
        latest.copyWith(
          items: [
            ...latest.items,
            ...next.items.where((note) => !known.contains(note.id)),
          ],
          total: next.total,
          loadingMore: false,
        ),
      );
    } catch (error) {
      if (!ref.mounted) return;
      final latest = state.hasValue ? state.requireValue : current;
      state = AsyncData(
        latest.copyWith(
          loadingMore: false,
          loadMoreError: ApiException.messageOf(
            error,
            fallback: 'Не удалось загрузить ещё',
          ),
        ),
      );
    }
  }
}

/// One page as the notifier needs it.
typedef NotesPageData = ({List<NoteSummary> items, int size, int total});

final notesListProvider = AsyncNotifierProvider.autoDispose
    .family<NotesListNotifier, NotesPage, NotesFilter>(
      NotesListNotifier.new,
      retry: _noRetry,
    );

/// Tags for the filter row, sorted. The server has no list of tags, so they
/// are collected from the newest notes (one page of 100), like the web does.
final noteTagsProvider = FutureProvider.autoDispose<List<String>>((ref) async {
  final page = await ref
      .watch(notesApiProvider)
      .list(size: NotesApi.tagsPageSize);
  return {for (final note in page.items) ...note.tags}.toList()..sort();
}, retry: _noRetry);

/// One whole note, for the editor.
final noteProvider = FutureProvider.autoDispose.family<Note, int>(
  (ref, id) => ref.watch(notesApiProvider).get(id),
  retry: _noRetry,
);

/// Commands on notes. Each one reloads the list and the tags afterwards, and
/// throws [ApiException] for the screen to show.
class NoteActions {
  const NoteActions(this._ref);

  final Ref _ref;

  NotesApi get _api => _ref.read(notesApiProvider);

  Future<Note> create(NoteDraft draft) async {
    final note = await _api.create(draft);
    _reload();
    return note;
  }

  Future<Note> update(int id, NoteDraft draft) async {
    final note = await _api.update(id, draft);
    _reload();
    return note;
  }

  Future<void> delete(int id) async {
    await _api.delete(id);
    _reload();
  }

  /// Pins or unpins from the list. The list has only the start of the text and
  /// `PUT` replaces the whole note, so the note is read first and sent back
  /// whole with only the pin changed (its text and tags stay).
  /// Returns whether the note is pinned now.
  Future<bool> togglePin(int id) async {
    final note = await _api.get(id);
    final pinned = !note.pinned;
    await _api.update(id, note.toDraft().copyWith(pinned: pinned));
    _reload();
    return pinned;
  }

  void _reload() {
    _ref
      ..invalidate(notesListProvider)
      ..invalidate(noteTagsProvider);
  }
}

final noteActionsProvider = Provider<NoteActions>(NoteActions.new);
