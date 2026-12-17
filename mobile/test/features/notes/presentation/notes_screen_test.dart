import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/notes/application/notes_providers.dart';
import 'package:flow_mobile/features/notes/presentation/note_editor_screen.dart';
import 'package:flow_mobile/features/notes/presentation/notes_screen.dart';
import 'package:flow_mobile/features/notes/presentation/widgets/load_more_footer.dart';
import 'package:flow_mobile/features/notes/presentation/widgets/note_tag_bar.dart';
import 'package:flow_mobile/features/notes/presentation/widgets/note_tile.dart';
import 'package:flow_mobile/features/notes/presentation/widgets/notes_search_field.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_notes_api.dart';
import '../notes_test_harness.dart';

void main() {
  useRussianLocale();

  /// The vertical list (the tags are a horizontal one).
  final noteList = find.descendant(
    of: find.byType(RefreshIndicator),
    matching: find.byType(Scrollable),
  );

  /// Types [text] into the search field and waits for the pause.
  Future<void> search(WidgetTester tester, String text) async {
    await tester.enterText(find.byKey(NotesSearchField.fieldKey), text);
    await tester.pump(NotesSearchField.pause);
    await settle(tester);
  }

  group('states', () {
    testWidgets('should_show_skeleton_when_notes_are_loading', (tester) async {
      final api = FakeNotesApi([noteOf(1)])..listGate = Completer<void>();

      await pumpNotes(tester, api);

      expect(find.byType(Skeleton), findsWidgets);
      expect(find.byType(NoteTile), findsNothing);
    });

    testWidgets('should_show_empty_state_when_there_are_no_notes', (
      tester,
    ) async {
      await pumpNotes(tester, FakeNotesApi());

      expect(find.text('Заметок пока нет'), findsOneWidget);
      expect(
        find.text('Запишите первую мысль, пока не забыли.'),
        findsOneWidget,
      );
      // The search and «Новая заметка» stay: the first note is one tap away.
      expect(find.byKey(NotesScreen.createButton), findsOneWidget);
      expect(find.byKey(NotesSearchField.fieldKey), findsOneWidget);
    });

    testWidgets('should_show_error_and_retry_when_notes_fail_to_load', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1)])
        ..listError = const ApiException(message: 'Сервер не отвечает');
      await pumpNotes(tester, api);

      expect(find.text('Сервер не отвечает'), findsOneWidget);

      api.listError = null;
      await tester.tap(find.text('Повторить'));
      await settle(tester);

      expect(find.byType(NoteTile), findsOneWidget);
    });
  });

  group('list', () {
    testWidgets('should_show_title_text_date_tags_and_pin_of_every_note', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(
          1,
          title: 'Идеи для диплома',
          content: 'Тема: рекомендательная система',
          pinned: true,
          tags: const ['диплом', 'идеи'],
        ),
        noteOf(2, title: 'Список покупок', content: 'Хлеб, молоко'),
        noteOf(3, title: 'Без текста'),
      ]);

      await pumpNotes(tester, api);

      expect(find.byType(NoteTile), findsNWidgets(3));
      expect(find.text('Идеи для диплома'), findsOneWidget);
      expect(find.text('Тема: рекомендательная система'), findsOneWidget);
      expect(find.text('Хлеб, молоко'), findsOneWidget);
      expect(find.text('15 декабря'), findsNWidgets(3));
      expect(find.text('#диплом'), findsWidgets);
      expect(find.text('#идеи'), findsWidgets);
      expect(find.byIcon(Icons.push_pin), findsOneWidget);
      expect(find.byIcon(Icons.push_pin_outlined), findsNWidgets(2));
    });

    testWidgets('should_put_the_pinned_notes_first', (tester) async {
      final api = FakeNotesApi([
        noteOf(1, title: 'Обычная'),
        noteOf(2, title: 'Закреплённая', pinned: true),
      ]);

      await pumpNotes(tester, api);

      final pinned = tester.getTopLeft(find.text('Закреплённая')).dy;
      final plain = tester.getTopLeft(find.text('Обычная')).dy;
      expect(pinned, lessThan(plain));
    });

    testWidgets('should_fit_a_narrow_phone_when_text_and_tags_are_long', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(
          1,
          title: 'Очень-длинноеназвание ' * 8,
          content: 'Очень длинный текст заметки без конца ' * 20,
          pinned: true,
          tags: [for (var i = 0; i < 5; i++) '${'ш' * 29}$i'],
        ),
      ]);

      await pumpNotes(tester, api);

      expect(find.byType(NoteTile), findsOneWidget);
      expect(tester.takeException(), isNull);
    });

    testWidgets(
      'should_open_the_editor_with_the_whole_note_when_a_card_is_tapped',
      (tester) async {
        final api = FakeNotesApi([
          noteOf(7, title: 'Диплом', content: 'Полный текст ' * 20),
        ]);
        await pumpNotes(tester, api);

        await tester.tap(find.byKey(const ValueKey('note.7')));
        await transition(tester);

        expect(find.byType(NoteEditorScreen), findsOneWidget);
        expect(api.getCalls, [7]);
        expect(find.text('Редактирование'), findsOneWidget);
        expect(find.widgetWithText(TextFormField, 'Диплом'), findsOneWidget);
      },
    );

    testWidgets('should_open_an_empty_editor_when_new_note_is_tapped', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1)]);
      await pumpNotes(tester, api);

      await tester.tap(find.byKey(NotesScreen.createButton));
      await transition(tester);

      expect(find.byType(NoteEditorScreen), findsOneWidget);
      expect(find.text('Новая заметка'), findsOneWidget);
      expect(api.getCalls, isEmpty);
    });

    testWidgets('should_tell_a_screen_reader_that_a_note_is_a_button', (
      tester,
    ) async {
      final semantics = tester.ensureSemantics();
      await pumpNotes(tester, FakeNotesApi([noteOf(7)]));

      expect(
        tester.getSemantics(find.byKey(const ValueKey('note.7'))),
        isSemantics(isButton: true, hasTapAction: true),
      );
      semantics.dispose();
    });

    // Back on the list, a route gives the focus to the field that had it:
    // on a phone the keyboard came up over the list again.
    for (final open in ['a_note', 'a_new_note']) {
      testWidgets('should_not_open_the_keyboard_again_after_$open', (
        tester,
      ) async {
        await pumpNotes(tester, FakeNotesApi([noteOf(7)]));
        await tester.showKeyboard(find.byKey(NotesSearchField.fieldKey));
        final search = tester
            .widget<EditableText>(
              find.descendant(
                of: find.byKey(NotesSearchField.fieldKey),
                matching: find.byType(EditableText),
              ),
            )
            .focusNode;
        expect(search.hasFocus, isTrue);

        await tester.tap(
          open == 'a_note'
              ? find.byKey(const ValueKey('note.7'))
              : find.byKey(NotesScreen.createButton),
        );
        await transition(tester);
        expect(find.byType(NoteEditorScreen), findsOneWidget);
        await tester.tap(find.byType(BackButton));
        await transition(tester);

        expect(find.byType(NoteEditorScreen), findsNothing);
        expect(search.hasFocus, isFalse);
        expect(tester.testTextInput.isVisible, isFalse);
      });
    }

    testWidgets('should_reload_the_list_when_it_is_pulled_down', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1)]);
      await pumpNotes(tester, api);
      expect(api.listCalls.where((c) => c.size == 20), hasLength(1));

      api.notes = [noteOf(2), noteOf(1)];
      await tester.fling(noteList, const Offset(0, 400), 1000);
      await tester.pump();
      await tester.pump(const Duration(seconds: 1));
      await tester.pump(const Duration(seconds: 1));

      expect(api.listCalls.where((c) => c.size == 20), hasLength(2));
      expect(find.byType(NoteTile), findsNWidgets(2));
    });
  });

  group('search', () {
    testWidgets('should_ask_only_after_a_pause_in_typing', (tester) async {
      final api = FakeNotesApi([
        noteOf(1, title: 'Курсовая работа'),
        noteOf(2, title: 'Список покупок'),
      ]);
      await pumpNotes(tester, api);
      final before = api.listCalls.length;

      await tester.enterText(find.byKey(NotesSearchField.fieldKey), 'курс');
      await tester.pump(const Duration(milliseconds: 299));
      expect(api.listCalls, hasLength(before));
      expect(find.byType(NoteTile), findsNWidgets(2));

      await tester.pump(const Duration(milliseconds: 1));
      await settle(tester);

      expect(api.listCalls.last.q, 'курс');
      expect(find.text('Курсовая работа'), findsOneWidget);
      expect(find.text('Список покупок'), findsNothing);
    });

    testWidgets('should_make_one_request_when_typing_continues', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1, title: 'Курсовая')]);
      await pumpNotes(tester, api);
      final before = api.listCalls.length;
      final field = find.byKey(NotesSearchField.fieldKey);

      await tester.enterText(field, 'к');
      await tester.pump(const Duration(milliseconds: 100));
      await tester.enterText(field, 'ку');
      await tester.pump(const Duration(milliseconds: 100));
      await tester.enterText(field, 'курс');
      await tester.pump(NotesSearchField.pause);
      await settle(tester);

      expect(api.listCalls, hasLength(before + 1));
      expect(api.listCalls.last.q, 'курс');
    });

    testWidgets('should_not_ask_again_when_only_spaces_are_typed', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1)]);
      await pumpNotes(tester, api);
      final before = api.listCalls.length;

      await search(tester, '   ');

      expect(api.listCalls, hasLength(before));
    });

    testWidgets(
      'should_apply_the_text_at_once_when_the_search_key_is_pressed',
      (tester) async {
        final api = FakeNotesApi([noteOf(1, title: 'Курсовая')]);
        await pumpNotes(tester, api);

        await tester.enterText(find.byKey(NotesSearchField.fieldKey), 'курс');
        await tester.testTextInput.receiveAction(TextInputAction.search);
        await settle(tester);

        expect(api.listCalls.last.q, 'курс');
      },
    );

    testWidgets('should_say_nothing_is_found_when_no_note_matches', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1, title: 'Курсовая')]);
      await pumpNotes(tester, api);

      await search(tester, 'рецепт');

      expect(find.text('Ничего не найдено'), findsOneWidget);
      expect(find.text('Попробуйте другой запрос или тег.'), findsOneWidget);
      expect(find.byType(NoteTile), findsNothing);
    });

    testWidgets('should_show_all_notes_again_when_the_search_is_cleared', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(1, title: 'Курсовая'),
        noteOf(2, title: 'Покупки'),
      ]);
      await pumpNotes(tester, api);
      await search(tester, 'курс');
      expect(find.byType(NoteTile), findsOneWidget);

      await tester.tap(find.byKey(NotesSearchField.clearKey));
      await settle(tester);

      expect(find.byType(NoteTile), findsNWidgets(2));
      expect(find.byKey(NotesSearchField.clearKey), findsNothing);
      expect(
        tester
            .widget<TextField>(find.byKey(NotesSearchField.fieldKey))
            .controller
            ?.text,
        isEmpty,
      );
    });
  });

  group('tags', () {
    testWidgets('should_show_all_and_the_tags_of_the_notes_sorted', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(1, tags: const ['идеи', 'диплом']),
        noteOf(2, tags: const ['учёба']),
      ]);

      await pumpNotes(tester, api);

      final bar = find.byKey(NoteTagBar.barKey);
      expect(
        find.descendant(of: bar, matching: find.text('Все')),
        findsOneWidget,
      );
      final diploma = tester.getTopLeft(
        find.byKey(NoteTagBar.tagKey('диплом')),
      );
      final ideas = tester.getTopLeft(find.byKey(NoteTagBar.tagKey('идеи')));
      expect(diploma.dx, lessThan(ideas.dx));
    });

    testWidgets('should_not_show_the_bar_when_no_note_has_a_tag', (
      tester,
    ) async {
      await pumpNotes(tester, FakeNotesApi([noteOf(1)]));

      expect(find.byKey(NoteTagBar.barKey), findsNothing);
    });

    testWidgets('should_keep_only_the_notes_with_the_tag_when_it_is_tapped', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(1, title: 'Про диплом', tags: const ['диплом']),
        noteOf(2, title: 'Про учёбу', tags: const ['учёба']),
        noteOf(3, title: 'Без тегов'),
      ]);
      await pumpNotes(tester, api);

      await tester.tap(find.byKey(NoteTagBar.tagKey('диплом')));
      await settle(tester);

      expect(api.listCalls.last.tag, 'диплом');
      expect(find.text('Про диплом'), findsOneWidget);
      expect(find.text('Про учёбу'), findsNothing);
      // The other tags stay on the bar to switch to.
      expect(find.byKey(NoteTagBar.tagKey('учёба')), findsOneWidget);

      await tester.tap(find.byKey(NoteTagBar.allKey));
      await settle(tester);

      expect(api.listCalls.last.tag, isNull);
      expect(find.byType(NoteTile), findsNWidgets(3));
    });

    testWidgets('should_combine_the_tag_with_the_search_text', (tester) async {
      final api = FakeNotesApi([
        noteOf(1, title: 'Курсовая', tags: const ['диплом']),
        noteOf(2, title: 'Курсовая по БД', tags: const ['учёба']),
      ]);
      await pumpNotes(tester, api);

      await tester.tap(find.byKey(NoteTagBar.tagKey('учёба')));
      await settle(tester);
      await search(tester, 'курс');

      expect(api.listCalls.last.q, 'курс');
      expect(api.listCalls.last.tag, 'учёба');
      expect(find.text('Курсовая по БД'), findsOneWidget);
      expect(find.text('Курсовая'), findsNothing);
    });

    testWidgets('should_say_nothing_is_found_when_the_tag_has_no_notes', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(1, tags: const ['диплом']),
      ]);
      final container = await pumpNotes(tester, api);
      await tester.tap(find.byKey(NoteTagBar.tagKey('диплом')));
      await settle(tester);

      // The last note with the tag loses it: the tag stays on the bar (it is
      // chosen) and the list says so.
      api.notes = [noteOf(1)];
      container
        ..invalidate(noteTagsProvider)
        ..invalidate(notesListProvider);
      await settle(tester);

      expect(find.text('Ничего не найдено'), findsOneWidget);
      expect(find.byKey(NoteTagBar.tagKey('диплом')), findsOneWidget);
    });
  });

  group('paging', () {
    FakeNotesApi apiWith25() =>
        FakeNotesApi([for (var id = 1; id <= 25; id++) noteOf(id)]);

    testWidgets('should_load_the_next_page_when_show_more_is_tapped', (
      tester,
    ) async {
      final api = apiWith25();
      await pumpNotes(tester, api);
      await tester.scrollUntilVisible(
        find.byKey(LoadMoreFooter.buttonKey),
        400,
        scrollable: noteList,
      );
      expect(find.text('Показать ещё'), findsOneWidget);

      await tester.tap(find.byKey(LoadMoreFooter.buttonKey));
      await settle(tester);

      expect(api.listCalls.last.page, 1);
      await tester.scrollUntilVisible(
        find.byKey(const ValueKey('note.25')),
        400,
        scrollable: noteList,
      );
      expect(find.byKey(LoadMoreFooter.buttonKey), findsNothing);
    });

    testWidgets('should_keep_the_loaded_notes_when_show_more_fails', (
      tester,
    ) async {
      final api = apiWith25();
      await pumpNotes(tester, api);
      await tester.scrollUntilVisible(
        find.byKey(LoadMoreFooter.buttonKey),
        400,
        scrollable: noteList,
      );

      api.listError = const ApiException(message: 'Нет соединения');
      await tester.tap(find.byKey(LoadMoreFooter.buttonKey));
      await settle(tester);

      expect(find.text('Нет соединения'), findsOneWidget);
      expect(find.text('Повторить'), findsOneWidget);
      // The 20 loaded notes are still there, the last one just above.
      expect(find.byKey(const ValueKey('note.20')), findsOneWidget);
    });
  });

  group('pin', () {
    testWidgets('should_pin_the_note_and_move_it_up_when_the_pin_is_tapped', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(1, title: 'Первая'),
        noteOf(2, title: 'Вторая', content: 'Текст второй', tags: const ['а']),
      ]);
      await pumpNotes(tester, api);

      await tester.tap(find.byKey(NoteTile.pinKey(2)));
      await settle(tester);

      expect(api.updated.single.id, 2);
      expect(api.updated.single.draft.pinned, isTrue);
      expect(find.text('Заметка закреплена'), findsOneWidget);
      expect(find.byIcon(Icons.push_pin), findsOneWidget);
      final second = tester.getTopLeft(find.text('Вторая')).dy;
      final first = tester.getTopLeft(find.text('Первая')).dy;
      expect(second, lessThan(first));
      // Pinning did not touch the text or the tags.
      final stored = api.notes.firstWhere((n) => n.id == 2);
      expect(stored.content, 'Текст второй');
      expect(stored.tags, ['а']);
    });

    testWidgets('should_unpin_a_pinned_note', (tester) async {
      final api = FakeNotesApi([noteOf(1, pinned: true)]);
      await pumpNotes(tester, api);

      await tester.tap(find.byKey(NoteTile.pinKey(1)));
      await settle(tester);

      expect(find.text('Заметка откреплена'), findsOneWidget);
      expect(find.byIcon(Icons.push_pin), findsNothing);
      expect(api.notes.single.pinned, isFalse);
    });

    testWidgets('should_show_snackbar_and_keep_the_pin_when_it_fails', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1)])
        ..updateError = const ApiException(message: 'Сервер не отвечает');
      await pumpNotes(tester, api);

      await tester.tap(find.byKey(NoteTile.pinKey(1)));
      await settle(tester);

      expect(find.text('Сервер не отвечает'), findsOneWidget);
      expect(find.byIcon(Icons.push_pin), findsNothing);
      expect(find.byKey(NoteTile.pinKey(1)), findsOneWidget);
    });

    testWidgets('should_show_a_spinner_and_ignore_taps_while_it_is_saving', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1)])..updateGate = Completer<void>();
      await pumpNotes(tester, api);

      await tester.tap(find.byKey(NoteTile.pinKey(1)));
      await tester.pump();
      await tester.tap(find.byKey(NoteTile.pinKey(1)), warnIfMissed: false);
      await tester.pump();

      expect(find.byType(CircularProgressIndicator), findsOneWidget);
      expect(api.updated, hasLength(1));

      api.updateGate!.complete();
      await settle(tester);
      expect(find.byType(CircularProgressIndicator), findsNothing);
    });

    testWidgets('should_not_open_the_editor_when_the_pin_is_tapped', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1)]);
      await pumpNotes(tester, api);

      await tester.tap(find.byKey(NoteTile.pinKey(1)));
      await settle(tester);

      expect(find.byType(NoteEditorScreen), findsNothing);
    });
  });
}
