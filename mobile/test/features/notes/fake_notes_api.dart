import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/api/page_response.dart';
import 'package:flow_mobile/features/notes/data/models/note.dart';
import 'package:flow_mobile/features/notes/data/models/note_draft.dart';
import 'package:flow_mobile/features/notes/data/models/note_summary.dart';
import 'package:flow_mobile/features/notes/data/notes_api.dart';

/// A note with a long title (to check ellipsis on a 360 px phone).
Note noteOf(
  int id, {
  String? title,
  String content = '',
  int? courseId,
  bool pinned = false,
  List<String> tags = const [],
}) => Note(
  id: id,
  title: title ?? 'Заметка $id с довольно длинным названием для узкого экрана',
  content: content,
  courseId: courseId,
  pinned: pinned,
  tags: tags,
  createdAt: DateTime(2026, 12, 10, 9),
);

/// NotesApi without HTTP: an in-memory backend that behaves like the real one
/// (`PUT` replaces the whole note; pinned first, then the recently edited;
/// `q` looks in the title and the text, `tag` keeps one tag).
///
/// * `*Error` is thrown by the call (after its gate, if any);
/// * `*Gate` holds the call until the completer completes;
/// * `*Calls` / `created` / `updated` / `deleted` list what the screen asked for.
class FakeNotesApi implements NotesApi {
  FakeNotesApi([List<Note>? notes]) : notes = [...?notes];

  /// Newest edit first.
  List<Note> notes;

  /// When every note was last edited (the date on the card).
  DateTime updatedAt = DateTime(2026, 12, 15, 10);

  Object? listError;
  Object? getError;
  Object? createError;
  Object? updateError;
  Object? deleteError;

  Completer<void>? listGate;
  Completer<void>? getGate;
  Completer<void>? updateGate;
  Completer<void>? deleteGate;

  final List<({String? q, String? tag, int page, int size})> listCalls = [];
  final List<int> getCalls = [];
  final List<NoteDraft> created = [];
  final List<({int id, NoteDraft draft})> updated = [];
  final List<int> deleted = [];

  int _nextId = 1000;

  NoteSummary summaryOf(Note n) => NoteSummary(
    id: n.id,
    title: n.title,
    preview: n.content.length > 100 ? n.content.substring(0, 100) : n.content,
    courseId: n.courseId,
    pinned: n.pinned,
    tags: [...n.tags]..sort(),
    updatedAt: updatedAt,
  );

  @override
  Future<PageResponse<NoteSummary>> list({
    String? q,
    String? tag,
    int page = 0,
    int size = NotesApi.pageSize,
  }) async {
    listCalls.add((q: q, tag: tag, page: page, size: size));
    if (listGate != null) await listGate!.future;
    if (listError != null) throw listError!;
    final text = q?.trim().toLowerCase() ?? '';
    final found = [
      for (final n in notes)
        if ((text.isEmpty ||
                '${n.title} ${n.content}'.toLowerCase().contains(text)) &&
            (tag == null || tag.isEmpty || n.tags.contains(tag)))
          n,
    ];
    final ordered = [
      ...found.where((n) => n.pinned),
      ...found.where((n) => !n.pinned),
    ];
    return PageResponse(
      items: [
        for (final n in ordered.skip(page * size).take(size)) summaryOf(n),
      ],
      page: page,
      size: size,
      total: ordered.length,
    );
  }

  @override
  Future<Note> get(int id) async {
    getCalls.add(id);
    if (getGate != null) await getGate!.future;
    if (getError != null) throw getError!;
    return notes.firstWhere(
      (n) => n.id == id,
      orElse: () => throw ApiException(
        message: 'Заметка $id не найдена',
        statusCode: 404,
      ),
    );
  }

  @override
  Future<Note> create(NoteDraft draft) async {
    if (createError != null) throw createError!;
    created.add(draft);
    final note = Note(
      id: _nextId++,
      title: draft.title.trim(),
      content: draft.content.trim(),
      courseId: draft.courseId,
      pinned: draft.pinned,
      tags: draft.tags,
      createdAt: DateTime(2026, 12, 15, 12),
    );
    notes = [note, ...notes];
    return note;
  }

  @override
  Future<Note> update(int id, NoteDraft draft) async {
    updated.add((id: id, draft: draft));
    if (updateGate != null) await updateGate!.future;
    if (updateError != null) throw updateError!;
    final replaced = Note(
      id: id,
      title: draft.title.trim(),
      content: draft.content.trim(),
      courseId: draft.courseId,
      pinned: draft.pinned,
      tags: draft.tags,
      createdAt: DateTime(2026, 12, 10, 9),
    );
    // Whatever the request lacks is gone: the real PUT replaces everything.
    notes = [replaced, ...notes.where((n) => n.id != id)];
    return replaced;
  }

  @override
  Future<void> delete(int id) async {
    deleted.add(id);
    if (deleteGate != null) await deleteGate!.future;
    if (deleteError != null) throw deleteError!;
    notes = [...notes.where((n) => n.id != id)];
  }
}
