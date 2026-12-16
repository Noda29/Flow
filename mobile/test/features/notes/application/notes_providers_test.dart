import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/features/notes/application/notes_providers.dart';
import 'package:flow_mobile/features/notes/data/models/note_draft.dart';
import 'package:flow_mobile/features/notes/data/notes_api.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';

import '../fake_notes_api.dart';

void main() {
  ProviderContainer containerFor(FakeNotesApi api) => ProviderContainer.test(
    overrides: [notesApiProvider.overrideWithValue(api)],
  );

  /// 25 notes: ids 1..25, so the list has two pages of 20.
  FakeNotesApi apiWith25() =>
      FakeNotesApi([for (var id = 1; id <= 25; id++) noteOf(id)]);

  const NotesFilter everything = (search: '', tag: null);

  group('NotesFilterNotifier', () {
    test('should_start_with_no_search_and_no_tag', () {
      final container = containerFor(FakeNotesApi())
        ..listen(notesFilterProvider, (_, _) {});

      expect(container.read(notesFilterProvider), everything);
    });

    test('should_trim_the_search_text_and_keep_the_tag', () {
      final container = containerFor(FakeNotesApi())
        ..listen(notesFilterProvider, (_, _) {});
      final filter = container.read(notesFilterProvider.notifier);

      filter.setTag('диплом');
      filter.setSearch('  курсовая ');

      expect(container.read(notesFilterProvider), (
        search: 'курсовая',
        tag: 'диплом',
      ));
    });

    test('should_clear_the_tag_and_keep_the_search_text', () {
      final container = containerFor(FakeNotesApi())
        ..listen(notesFilterProvider, (_, _) {});
      final filter = container.read(notesFilterProvider.notifier)
        ..setSearch('план')
        ..setTag('идеи');

      filter.setTag(null);

      expect(container.read(notesFilterProvider), (search: 'план', tag: null));
    });

    test('should_not_notify_when_the_same_filter_is_set_again', () {
      final container = containerFor(FakeNotesApi());
      var changes = 0;
      container.listen(notesFilterProvider, (_, _) => changes++);
      final filter = container.read(notesFilterProvider.notifier)
        ..setSearch('план')
        ..setTag('идеи');
      expect(changes, 2);

      filter
        ..setSearch(' план ')
        ..setTag('идеи');

      expect(changes, 2);
    });
  });

  group('notesListProvider', () {
    test('should_load_the_first_page_for_the_filter', () async {
      final api = apiWith25();
      final provider = notesListProvider(everything);
      final container = containerFor(api)..listen(provider, (_, _) {});

      final page = await container.read(provider.future);

      expect(page.items, hasLength(20));
      expect(page.total, 25);
      expect(page.hasNext, isTrue);
      expect(api.listCalls.single, (q: '', tag: null, page: 0, size: 20));
    });

    test('should_ask_for_the_search_text_and_the_tag_of_the_filter', () async {
      final api = FakeNotesApi([
        noteOf(1, title: 'Курсовая', tags: const ['диплом']),
        noteOf(2, title: 'Курсовая по БД', tags: const ['учёба']),
        noteOf(3, title: 'Список покупок', tags: const ['диплом']),
      ]);
      final provider = notesListProvider((search: 'курсовая', tag: 'диплом'));
      final container = containerFor(api)..listen(provider, (_, _) {});

      final page = await container.read(provider.future);

      expect(api.listCalls.single.q, 'курсовая');
      expect(api.listCalls.single.tag, 'диплом');
      expect(page.items.map((n) => n.id), [1]);
    });

    test('should_keep_the_lists_of_two_filters_apart', () async {
      final api = FakeNotesApi([
        noteOf(1, tags: const ['диплом']),
        noteOf(2, tags: const ['учёба']),
      ]);
      final diploma = notesListProvider((search: '', tag: 'диплом'));
      final study = notesListProvider((search: '', tag: 'учёба'));
      final container = containerFor(api)
        ..listen(diploma, (_, _) {})
        ..listen(study, (_, _) {});

      final first = await container.read(diploma.future);
      final second = await container.read(study.future);

      expect(first.items.map((n) => n.id), [1]);
      expect(second.items.map((n) => n.id), [2]);
    });

    test('should_append_the_next_page_when_load_more_is_called', () async {
      final api = apiWith25();
      final provider = notesListProvider(everything);
      final container = containerFor(api)..listen(provider, (_, _) {});
      await container.read(provider.future);

      await container.read(provider.notifier).loadMore();

      final page = container.read(provider).requireValue;
      expect(page.items.map((n) => n.id), [
        for (var id = 1; id <= 25; id++) id,
      ]);
      expect(page.hasNext, isFalse);
      expect(page.loadingMore, isFalse);
      expect(api.listCalls.last.page, 1);
    });

    test(
      'should_not_repeat_a_note_when_the_list_shifted_between_pages',
      () async {
        final api = apiWith25();
        final provider = notesListProvider(everything);
        final container = containerFor(api)..listen(provider, (_, _) {});
        await container.read(provider.future);
        // A note is written on top while the student reads: page 1 now starts
        // with notes that page 0 has already shown.
        api.notes = [noteOf(99), ...api.notes];

        await container.read(provider.notifier).loadMore();

        final ids = container
            .read(provider)
            .requireValue
            .items
            .map((n) => n.id)
            .toList();
        expect(ids.toSet(), hasLength(ids.length));
        expect(ids, [for (var id = 1; id <= 25; id++) id]);
      },
    );

    test(
      'should_ignore_a_second_load_more_while_the_first_is_running',
      () async {
        final api = apiWith25();
        final provider = notesListProvider(everything);
        final container = containerFor(api)..listen(provider, (_, _) {});
        await container.read(provider.future);
        api.listGate = Completer<void>();

        final first = container.read(provider.notifier).loadMore();
        final second = container.read(provider.notifier).loadMore();
        expect(container.read(provider).requireValue.loadingMore, isTrue);
        api.listGate!.complete();
        await Future.wait([first, second]);

        expect(api.listCalls.where((c) => c.page == 1), hasLength(1));
        expect(container.read(provider).requireValue.items, hasLength(25));
      },
    );

    test(
      'should_keep_loaded_notes_and_report_the_error_when_load_more_fails',
      () async {
        final api = apiWith25();
        final provider = notesListProvider(everything);
        final container = containerFor(api)..listen(provider, (_, _) {});
        await container.read(provider.future);
        api.listError = const ApiException(message: 'Сервер не отвечает');

        await container.read(provider.notifier).loadMore();

        var page = container.read(provider).requireValue;
        expect(page.items, hasLength(20));
        expect(page.loadMoreError, 'Сервер не отвечает');
        expect(page.loadingMore, isFalse);

        // «Повторить» works once the server is back.
        api.listError = null;
        await container.read(provider.notifier).loadMore();
        page = container.read(provider).requireValue;
        expect(page.items, hasLength(25));
        expect(page.loadMoreError, isNull);
      },
    );

    test('should_surface_the_error_when_the_first_page_fails', () async {
      final api = apiWith25()
        ..listError = const ApiException(message: 'Нет соединения');
      final provider = notesListProvider(everything);
      final container = containerFor(api)..listen(provider, (_, _) {});

      await expectLater(
        container.read(provider.future),
        throwsA(isA<ApiException>()),
      );

      expect(container.read(provider).hasError, isTrue);
    });
  });

  group('noteTagsProvider', () {
    test(
      'should_collect_the_tags_of_all_notes_sorted_and_without_repeats',
      () async {
        final api = FakeNotesApi([
          noteOf(1, tags: const ['идеи', 'диплом']),
          noteOf(2, tags: const ['диплом', 'учёба']),
          noteOf(3),
        ]);
        final container = containerFor(api)
          ..listen(noteTagsProvider, (_, _) {});

        final tags = await container.read(noteTagsProvider.future);

        expect(tags, ['диплом', 'идеи', 'учёба']);
        // One page of 100 notes, whatever the list is filtered by.
        expect(api.listCalls.single, (q: null, tag: null, page: 0, size: 100));
      },
    );

    test('should_be_empty_when_no_note_has_a_tag', () async {
      final container = containerFor(FakeNotesApi([noteOf(1)]))
        ..listen(noteTagsProvider, (_, _) {});

      expect(await container.read(noteTagsProvider.future), isEmpty);
    });
  });

  group('noteProvider', () {
    test('should_load_the_whole_note', () async {
      final api = FakeNotesApi([
        noteOf(7, title: 'Диплом', content: 'Глава ' * 40, pinned: true),
      ]);
      final provider = noteProvider(7);
      final container = containerFor(api)..listen(provider, (_, _) {});

      final note = await container.read(provider.future);

      expect(note.title, 'Диплом');
      expect(note.content, 'Глава ' * 40);
      expect(note.pinned, isTrue);
    });

    test(
      'should_fail_with_the_server_message_when_the_note_is_not_found',
      () async {
        final provider = noteProvider(404);
        final container = containerFor(FakeNotesApi())
          ..listen(provider, (_, _) {});

        await expectLater(
          container.read(provider.future),
          throwsA(
            isA<ApiException>().having((e) => e.statusCode, 'status', 404),
          ),
        );
      },
    );
  });

  group('NoteActions', () {
    test(
      'should_reload_the_list_and_the_tags_after_a_note_is_created',
      () async {
        final api = FakeNotesApi([
          noteOf(1, tags: const ['идеи']),
        ]);
        final list = notesListProvider(everything);
        final container = containerFor(api)
          ..listen(list, (_, _) {})
          ..listen(noteTagsProvider, (_, _) {});
        await container.read(list.future);
        expect(await container.read(noteTagsProvider.future), ['идеи']);

        await container
            .read(noteActionsProvider)
            .create(const NoteDraft(title: 'Новая', tags: ['диплом']));

        expect(api.created.single.title, 'Новая');
        final page = await container.read(list.future);
        expect(page.items.map((n) => n.title), ['Новая', noteOf(1).title]);
        expect(await container.read(noteTagsProvider.future), [
          'диплом',
          'идеи',
        ]);
      },
    );

    test('should_reload_the_list_after_a_note_is_edited', () async {
      final api = FakeNotesApi([noteOf(1, title: 'Старое')]);
      final list = notesListProvider(everything);
      final container = containerFor(api)..listen(list, (_, _) {});
      await container.read(list.future);

      await container
          .read(noteActionsProvider)
          .update(1, const NoteDraft(title: 'Новое'));

      expect(api.updated.single.id, 1);
      final page = await container.read(list.future);
      expect(page.items.single.title, 'Новое');
    });

    test('should_reload_the_list_after_a_note_is_deleted', () async {
      final api = FakeNotesApi([noteOf(1), noteOf(2)]);
      final list = notesListProvider(everything);
      final container = containerFor(api)..listen(list, (_, _) {});
      await container.read(list.future);

      await container.read(noteActionsProvider).delete(1);

      expect(api.deleted, [1]);
      final page = await container.read(list.future);
      expect(page.items.map((n) => n.id), [2]);
    });

    test('should_pin_the_note_with_its_whole_text_and_tags', () async {
      // The list shows only 100 characters; the whole text must go back.
      final text = 'Длинный текст заметки. ' * 30;
      final api = FakeNotesApi([
        noteOf(
          5,
          title: 'Диплом',
          content: text,
          courseId: 3,
          tags: const ['диплом', 'идеи'],
        ),
      ]);
      final container = containerFor(api);

      final pinned = await container.read(noteActionsProvider).togglePin(5);

      expect(pinned, isTrue);
      expect(api.getCalls, [5]);
      final sent = api.updated.single.draft;
      expect(sent.pinned, isTrue);
      expect(sent.content, text);
      expect(sent.tags, ['диплом', 'идеи']);
      expect(sent.courseId, 3);
      expect(sent.title, 'Диплом');
    });

    test('should_unpin_a_pinned_note', () async {
      final api = FakeNotesApi([noteOf(5, pinned: true)]);
      final container = containerFor(api);

      final pinned = await container.read(noteActionsProvider).togglePin(5);

      expect(pinned, isFalse);
      expect(api.updated.single.draft.pinned, isFalse);
      expect(api.notes.single.pinned, isFalse);
    });

    test('should_not_write_anything_when_the_note_cannot_be_read', () async {
      final api = FakeNotesApi([noteOf(5)])
        ..getError = const ApiException(message: 'Заметка не найдена');
      final container = containerFor(api);

      await expectLater(
        container.read(noteActionsProvider).togglePin(5),
        throwsA(isA<ApiException>()),
      );

      expect(api.updated, isEmpty);
    });

    test('should_pass_the_error_on_when_a_command_fails', () async {
      final api = FakeNotesApi()
        ..createError = const ApiException(message: 'Недостаточно прав');
      final container = containerFor(api);

      await expectLater(
        container.read(noteActionsProvider).create(const NoteDraft(title: 'x')),
        throwsA(
          isA<ApiException>().having(
            (e) => e.message,
            'message',
            'Недостаточно прав',
          ),
        ),
      );
    });
  });
}
