import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flow_mobile/core/api/api_client.dart';
import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flow_mobile/features/notes/data/models/note_draft.dart';
import 'package:flow_mobile/features/notes/data/notes_api.dart';
import 'package:flutter_test/flutter_test.dart';

/// Answers every request with [body] (or an empty 204 when it is null) and
/// remembers the request (no network).
class _StubAdapter implements HttpClientAdapter {
  _StubAdapter(this.body);

  final Object? body;
  RequestOptions? last;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    last = options;
    if (body == null) return ResponseBody.fromString('', 204);
    return ResponseBody.fromString(
      jsonEncode(body),
      200,
      headers: {
        Headers.contentTypeHeader: ['application/json'],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

const Map<String, Object?> _note = {
  'id': 7,
  'title': 'Идеи',
  'content': 'Текст',
  'pinned': true,
  'tags': ['диплом'],
};

void main() {
  NotesApi apiWith(_StubAdapter adapter) {
    final dio = Dio(BaseOptions(baseUrl: 'https://api.test'))
      ..httpClientAdapter = adapter;
    return NotesApi(
      ApiClient(tokenStorage: InMemoryTokenStorage('jwt'), dio: dio),
    );
  }

  test('should_ask_for_the_first_page_when_no_filter_is_set', () async {
    final adapter = _StubAdapter({
      'items': [
        {
          'id': 1,
          'title': 'Идеи',
          'preview': 'Текст',
          'pinned': true,
          'tags': ['диплом'],
          'updatedAt': '2026-12-15T10:30:00Z',
        },
      ],
      'page': 0,
      'size': 20,
      'total': 1,
    });

    final page = await apiWith(adapter).list();

    expect(adapter.last?.method, 'GET');
    expect(adapter.last?.path, '/api/notes');
    expect(adapter.last?.queryParameters, {'page': 0, 'size': 20});
    expect(page.items.single.title, 'Идеи');
    expect(page.items.single.pinned, isTrue);
    expect(page.total, 1);
  });

  test('should_send_the_search_text_and_the_tag_when_they_are_set', () async {
    final adapter = _StubAdapter({
      'items': [],
      'page': 2,
      'size': 20,
      'total': 0,
    });

    await apiWith(adapter).list(q: '  курсовая ', tag: 'диплом', page: 2);

    expect(adapter.last?.queryParameters, {
      'q': 'курсовая',
      'tag': 'диплом',
      'page': 2,
      'size': 20,
    });
  });

  test('should_leave_out_a_blank_search_text_and_tag', () async {
    final adapter = _StubAdapter({
      'items': [],
      'page': 0,
      'size': 100,
      'total': 0,
    });

    await apiWith(adapter).list(q: '   ', tag: '', size: 100);

    expect(adapter.last?.queryParameters, {'page': 0, 'size': 100});
  });

  test('should_get_the_whole_note_when_it_is_opened', () async {
    final adapter = _StubAdapter(_note);

    final note = await apiWith(adapter).get(7);

    expect(adapter.last?.method, 'GET');
    expect(adapter.last?.path, '/api/notes/7');
    expect(note.title, 'Идеи');
    expect(note.tags, ['диплом']);
  });

  test('should_post_the_draft_when_a_note_is_created', () async {
    final adapter = _StubAdapter(_note);

    await apiWith(adapter).create(
      const NoteDraft(title: 'Идеи', content: 'Текст', tags: ['диплом']),
    );

    expect(adapter.last?.method, 'POST');
    expect(adapter.last?.path, '/api/notes');
    expect(adapter.last?.data, {
      'title': 'Идеи',
      'content': 'Текст',
      'pinned': false,
      'tags': ['диплом'],
    });
  });

  test('should_put_pin_tags_and_course_when_a_note_is_edited', () async {
    final adapter = _StubAdapter(_note);

    await apiWith(adapter).update(
      7,
      const NoteDraft(
        title: 'Идеи',
        content: 'Текст',
        courseId: 3,
        pinned: true,
        tags: ['диплом', 'идеи'],
      ),
    );

    expect(adapter.last?.method, 'PUT');
    expect(adapter.last?.path, '/api/notes/7');
    // PUT replaces the whole note: all of these must be in the body.
    expect(adapter.last?.data, {
      'title': 'Идеи',
      'content': 'Текст',
      'courseId': 3,
      'pinned': true,
      'tags': ['диплом', 'идеи'],
    });
  });

  test('should_delete_the_note_when_the_answer_is_empty', () async {
    final adapter = _StubAdapter(null);

    await apiWith(adapter).delete(7);

    expect(adapter.last?.method, 'DELETE');
    expect(adapter.last?.path, '/api/notes/7');
  });

  test('should_throw_api_exception_when_the_answer_is_not_an_object', () async {
    final adapter = _StubAdapter(['unexpected']);

    expect(
      apiWith(adapter).get(7),
      throwsA(
        isA<ApiException>().having(
          (e) => e.message,
          'message',
          'Некорректный ответ сервера',
        ),
      ),
    );
  });
}
