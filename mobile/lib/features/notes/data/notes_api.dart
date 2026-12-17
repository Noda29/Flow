import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import '../../../core/api/page_response.dart';
import 'models/note.dart';
import 'models/note_draft.dart';
import 'models/note_summary.dart';

/// Personal notes. Contract: frontend/src/api/generated/notes/notes.ts and
/// backend `app.flow.notes.api.NoteController`. A note of someone else is
/// «не найдена» (404) for everybody.
class NotesApi {
  const NotesApi(this._client);

  final ApiClient _client;

  /// Page size of the list (server allows 1..100, default 20).
  static const int pageSize = 20;

  /// How many notes are read to collect the tags for the filter (the server
  /// has no list of tags; this is the largest page it allows).
  static const int tagsPageSize = 100;

  /// `GET /api/notes?q&tag&page&size`: pinned first, then the recently edited.
  /// [q] looks for a substring in the title and the text, [tag] keeps the
  /// notes with that tag. A blank [q] or [tag] is left out of the request.
  Future<PageResponse<NoteSummary>> list({
    String? q,
    String? tag,
    int page = 0,
    int size = pageSize,
  }) async {
    final text = q?.trim() ?? '';
    final label = tag?.trim() ?? '';
    return PageResponse.fromJson(
      _map(
        await _client.get(
          '/api/notes',
          query: {
            if (text.isNotEmpty) 'q': text,
            if (label.isNotEmpty) 'tag': label,
            'page': page,
            'size': size,
          },
        ),
      ),
      NoteSummary.fromJson,
    );
  }

  /// `GET /api/notes/{id}`: the whole note.
  Future<Note> get(int id) async =>
      Note.fromJson(_map(await _client.get('/api/notes/$id')));

  /// `POST /api/notes`.
  Future<Note> create(NoteDraft draft) async => Note.fromJson(
    _map(await _client.post('/api/notes', body: draft.toJson())),
  );

  /// `PUT /api/notes/{id}`: replaces the whole note (see [NoteDraft]).
  Future<Note> update(int id, NoteDraft draft) async => Note.fromJson(
    _map(await _client.put('/api/notes/$id', body: draft.toJson())),
  );

  /// `DELETE /api/notes/{id}` (204, no body).
  Future<void> delete(int id) async {
    await _client.delete('/api/notes/$id');
  }

  static Map<String, dynamic> _map(Object? json) {
    if (json is Map<String, dynamic>) return json;
    throw const ApiException(message: 'Некорректный ответ сервера');
  }
}

final notesApiProvider = Provider<NotesApi>(
  (ref) => NotesApi(ref.watch(apiClientProvider)),
);
