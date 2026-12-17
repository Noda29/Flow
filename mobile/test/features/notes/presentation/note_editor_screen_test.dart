import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/notes/data/models/note_tags.dart';
import 'package:flow_mobile/features/notes/presentation/note_editor_screen.dart';
import 'package:flow_mobile/features/notes/presentation/notes_screen.dart';
import 'package:flow_mobile/features/notes/presentation/widgets/note_tile.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_notes_api.dart';
import '../notes_test_harness.dart';

void main() {
  useRussianLocale();

  /// Opens «Новая заметка» from the list, as a student does.
  Future<void> openNew(WidgetTester tester, FakeNotesApi api) async {
    await pumpNotes(tester, api);
    await tester.tap(find.byKey(NotesScreen.createButton));
    await transition(tester);
  }

  /// Opens the note [id] from the list (the whole note is asked for).
  Future<void> openNote(WidgetTester tester, FakeNotesApi api, int id) async {
    await pumpNotes(tester, api);
    await tester.tap(find.byKey(ValueKey('note.$id')));
    await transition(tester);
  }

  Future<void> typeInto(WidgetTester tester, Key field, String text) async {
    await tester.enterText(find.byKey(field), text);
    await tester.pump();
  }

  String textIn(WidgetTester tester, Key field) => tester
      .widget<EditableText>(
        find.descendant(
          of: find.byKey(field),
          matching: find.byType(EditableText),
        ),
      )
      .controller
      .text;

  Future<void> tap(WidgetTester tester, Key key) async {
    await tester.ensureVisible(find.byKey(key));
    await tester.pump();
    await tester.tap(find.byKey(key));
  }

  /// Taps «Сохранить» and lets the call finish; the editor may close.
  Future<void> save(WidgetTester tester) async {
    await tap(tester, NoteForm.saveButton);
    await settle(tester);
    await transition(tester);
  }

  bool pinned(WidgetTester tester) =>
      tester.widget<SwitchListTile>(find.byKey(NoteForm.pinSwitch)).value;

  final inSaveButton = find.descendant(
    of: find.byKey(NoteForm.saveButton),
    matching: find.byType(CircularProgressIndicator),
  );

  group('new note', () {
    testWidgets('should_open_an_empty_form_without_a_delete_button', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1)]);

      await openNew(tester, api);

      expect(find.byType(NoteEditorScreen), findsOneWidget);
      expect(find.text('Новая заметка'), findsOneWidget);
      expect(textIn(tester, NoteForm.titleField), isEmpty);
      expect(textIn(tester, NoteForm.contentField), isEmpty);
      expect(textIn(tester, NoteForm.tagsField), isEmpty);
      expect(pinned(tester), isFalse);
      expect(find.byKey(NoteForm.saveButton), findsOneWidget);
      expect(find.byKey(NoteForm.deleteButton), findsNothing);
      expect(api.getCalls, isEmpty);
    });

    testWidgets('should_ask_for_a_title_when_it_is_empty', (tester) async {
      final api = FakeNotesApi();
      await openNew(tester, api);

      await save(tester);

      expect(find.text('Введите заголовок'), findsOneWidget);
      expect(api.created, isEmpty);
      expect(find.byType(NoteEditorScreen), findsOneWidget);
    });

    testWidgets('should_ask_for_a_title_when_it_is_only_spaces', (
      tester,
    ) async {
      final api = FakeNotesApi();
      await openNew(tester, api);

      await typeInto(tester, NoteForm.titleField, '   ');
      await typeInto(tester, NoteForm.contentField, 'Текст без заголовка');
      await save(tester);

      expect(find.text('Введите заголовок'), findsOneWidget);
      expect(api.created, isEmpty);
    });

    testWidgets('should_create_the_note_and_show_it_in_the_list', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(1, title: 'Старая')]);
      await openNew(tester, api);

      await typeInto(tester, NoteForm.titleField, 'Идеи для диплома');
      await typeInto(tester, NoteForm.contentField, 'Тема: рекомендации');
      await typeInto(tester, NoteForm.tagsField, '#Диплом, идеи, диплом');
      await tester.tap(find.byKey(NoteForm.pinSwitch));
      await tester.pump();
      await save(tester);

      final sent = api.created.single;
      expect(sent.title, 'Идеи для диплома');
      expect(sent.content, 'Тема: рекомендации');
      expect(sent.tags, ['диплом', 'идеи']);
      expect(sent.pinned, isTrue);
      expect(sent.courseId, isNull);
      // The editor is closed, the list shows the note first and says so.
      expect(find.byType(NoteEditorScreen), findsNothing);
      expect(find.text('Заметка создана'), findsOneWidget);
      final created = tester.getTopLeft(find.text('Идеи для диплома')).dy;
      final old = tester.getTopLeft(find.text('Старая')).dy;
      expect(created, lessThan(old));
      expect(find.byIcon(Icons.push_pin), findsOneWidget);
    });

    testWidgets('should_create_a_note_without_text_tags_and_pin', (
      tester,
    ) async {
      final api = FakeNotesApi();
      await openNew(tester, api);

      await typeInto(tester, NoteForm.titleField, 'Купить учебник');
      await save(tester);

      final sent = api.created.single;
      expect(sent.title, 'Купить учебник');
      expect(sent.content, isEmpty);
      expect(sent.tags, isEmpty);
      expect(sent.pinned, isFalse);
      expect(find.text('Купить учебник'), findsOneWidget);
    });

    testWidgets('should_show_the_tags_as_badges_while_typing', (tester) async {
      await openNew(tester, FakeNotesApi());

      await typeInto(tester, NoteForm.tagsField, '#Диплом, идеи');

      final form = find.byType(NoteForm);
      expect(
        find.descendant(of: form, matching: find.text('#диплом')),
        findsOneWidget,
      );
      expect(
        find.descendant(of: form, matching: find.text('#идеи')),
        findsOneWidget,
      );
    });

    testWidgets('should_refuse_six_tags', (tester) async {
      final api = FakeNotesApi();
      await openNew(tester, api);

      await typeInto(tester, NoteForm.titleField, 'Заметка');
      await typeInto(tester, NoteForm.tagsField, 'а, б, в, г, д, е');
      // The error is there while typing, before «Сохранить» is tapped.
      expect(find.text(NoteTags.problem), findsOneWidget);
      await save(tester);

      expect(find.text(NoteTags.problem), findsOneWidget);
      expect(api.created, isEmpty);
      expect(find.byType(NoteEditorScreen), findsOneWidget);
    });

    testWidgets('should_refuse_a_tag_longer_than_thirty_characters', (
      tester,
    ) async {
      final api = FakeNotesApi();
      await openNew(tester, api);

      await typeInto(tester, NoteForm.titleField, 'Заметка');
      await typeInto(tester, NoteForm.tagsField, 'ш' * 31);
      await save(tester);

      expect(find.text(NoteTags.problem), findsOneWidget);
      expect(api.created, isEmpty);
    });

    testWidgets('should_accept_five_tags_of_thirty_characters', (tester) async {
      final api = FakeNotesApi();
      await openNew(tester, api);
      final tags = [for (var i = 0; i < 5; i++) '${'ш' * 29}$i'];

      await typeInto(tester, NoteForm.titleField, 'Заметка');
      await typeInto(tester, NoteForm.tagsField, tags.join(', '));
      await save(tester);

      expect(find.text(NoteTags.problem), findsNothing);
      expect(api.created.single.tags, tags);
    });

    testWidgets('should_count_tags_after_the_repeats_are_gone', (tester) async {
      final api = FakeNotesApi();
      await openNew(tester, api);

      await typeInto(tester, NoteForm.titleField, 'Заметка');
      // Six words, five different tags.
      await typeInto(tester, NoteForm.tagsField, 'а, А, б, в, г, д');
      await save(tester);

      expect(api.created.single.tags, ['а', 'б', 'в', 'г', 'д']);
    });

    testWidgets('should_forget_the_error_when_the_tags_are_fixed', (
      tester,
    ) async {
      final api = FakeNotesApi();
      await openNew(tester, api);

      await typeInto(tester, NoteForm.titleField, 'Заметка');
      await typeInto(tester, NoteForm.tagsField, 'а, б, в, г, д, е');
      expect(find.text(NoteTags.problem), findsOneWidget);
      await typeInto(tester, NoteForm.tagsField, 'а, б');

      expect(find.text(NoteTags.problem), findsNothing);
      await save(tester);
      expect(api.created.single.tags, ['а', 'б']);
    });
  });

  group('server errors', () {
    testWidgets('should_show_server_errors_under_their_fields', (tester) async {
      final api = FakeNotesApi()
        ..createError = const ApiException(
          message: 'Ошибка валидации',
          statusCode: 400,
          fieldErrors: {
            'title': 'размер должен быть от 1 до 200',
            'tags[0]': 'размер должен быть от 1 до 30',
          },
        );
      await openNew(tester, api);

      await typeInto(tester, NoteForm.titleField, 'Заметка');
      await typeInto(tester, NoteForm.tagsField, 'тег');
      await save(tester);

      expect(find.text('размер должен быть от 1 до 200'), findsOneWidget);
      expect(find.text('размер должен быть от 1 до 30'), findsOneWidget);
      // Both errors have an input of their own: no extra line.
      expect(find.text('Ошибка валидации'), findsNothing);
      expect(find.byType(NoteEditorScreen), findsOneWidget);
    });

    testWidgets('should_show_the_message_when_an_error_has_no_field', (
      tester,
    ) async {
      final api = FakeNotesApi()
        ..createError = const ApiException(
          message: 'Нет доступа к курсу',
          statusCode: 403,
        );
      await openNew(tester, api);

      await typeInto(tester, NoteForm.titleField, 'Заметка');
      await save(tester);

      expect(find.text('Нет доступа к курсу'), findsOneWidget);
      // The typed text is not lost and the form is usable again.
      expect(textIn(tester, NoteForm.titleField), 'Заметка');
      expect(
        tester.widget<TextFormField>(find.byKey(NoteForm.titleField)).enabled,
        isTrue,
      );
    });

    testWidgets('should_show_a_general_text_when_the_failure_is_unknown', (
      tester,
    ) async {
      final api = FakeNotesApi()..createError = StateError('boom');
      await openNew(tester, api);

      await typeInto(tester, NoteForm.titleField, 'Заметка');
      await save(tester);

      expect(find.text('Не удалось сохранить заметку'), findsOneWidget);
    });

    testWidgets('should_save_on_the_second_try_and_drop_the_old_error', (
      tester,
    ) async {
      final api = FakeNotesApi()
        ..createError = const ApiException(message: 'Сервер не отвечает');
      await openNew(tester, api);
      await typeInto(tester, NoteForm.titleField, 'Заметка');
      await save(tester);
      expect(find.text('Сервер не отвечает'), findsOneWidget);

      api.createError = null;
      await save(tester);

      expect(api.created.single.title, 'Заметка');
      expect(find.byType(NoteEditorScreen), findsNothing);
      expect(find.text('Сервер не отвечает'), findsNothing);
    });
  });

  group('existing note', () {
    testWidgets('should_show_skeleton_while_the_note_loads', (tester) async {
      final api = FakeNotesApi([noteOf(7, title: 'Диплом')]);
      await pumpNotes(tester, api);
      api.getGate = Completer<void>();

      await tester.tap(find.byKey(const ValueKey('note.7')));
      await transition(tester);

      expect(find.byType(NoteEditorScreen), findsOneWidget);
      expect(find.byType(Skeleton), findsWidgets);
      expect(find.byKey(NoteForm.titleField), findsNothing);

      api.getGate!.complete();
      await settle(tester);

      expect(find.byKey(NoteForm.titleField), findsOneWidget);
      expect(textIn(tester, NoteForm.titleField), 'Диплом');
    });

    testWidgets('should_show_error_and_retry_when_the_note_does_not_load', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(7, title: 'Диплом')]);
      await pumpNotes(tester, api);
      api.getError = const ApiException(
        message: 'Заметка не найдена',
        statusCode: 404,
      );

      await tester.tap(find.byKey(const ValueKey('note.7')));
      await transition(tester);
      await settle(tester);

      expect(find.text('Заметка не найдена'), findsOneWidget);
      expect(find.byKey(NoteForm.titleField), findsNothing);

      api.getError = null;
      await tester.tap(find.text('Повторить'));
      await settle(tester);

      expect(textIn(tester, NoteForm.titleField), 'Диплом');
    });

    testWidgets('should_fill_the_form_with_the_whole_note', (tester) async {
      // The list shows 100 characters of the text: the form needs all of it.
      final text = 'Длинный текст заметки. ' * 20;
      final api = FakeNotesApi([
        noteOf(
          7,
          title: 'Диплом',
          content: text,
          pinned: true,
          tags: const ['диплом', 'идеи'],
        ),
      ]);

      await openNote(tester, api, 7);

      expect(find.text('Редактирование'), findsOneWidget);
      expect(textIn(tester, NoteForm.titleField), 'Диплом');
      expect(textIn(tester, NoteForm.contentField), text);
      expect(textIn(tester, NoteForm.tagsField), 'диплом, идеи');
      expect(pinned(tester), isTrue);
      expect(find.byKey(NoteForm.deleteButton), findsOneWidget);
    });

    testWidgets(
      'should_keep_pin_tags_course_and_text_when_only_the_title_changes',
      (tester) async {
        // PUT replaces the whole note: whatever the form does not send is lost.
        final text = 'Длинный текст заметки. ' * 20;
        final api = FakeNotesApi([
          noteOf(
            7,
            title: 'Диплом',
            content: text,
            courseId: 3,
            pinned: true,
            tags: const ['диплом', 'идеи'],
          ),
        ]);
        await openNote(tester, api, 7);

        await typeInto(tester, NoteForm.titleField, 'Диплом (черновик)');
        await save(tester);

        final sent = api.updated.single;
        expect(sent.id, 7);
        expect(sent.draft.title, 'Диплом (черновик)');
        expect(sent.draft.content, text);
        expect(sent.draft.courseId, 3);
        expect(sent.draft.pinned, isTrue);
        expect(sent.draft.tags, ['диплом', 'идеи']);
        // What the server holds afterwards, and what the list shows.
        final stored = api.notes.firstWhere((n) => n.id == 7);
        expect(stored.pinned, isTrue);
        expect(stored.tags, ['диплом', 'идеи']);
        expect(stored.courseId, 3);
        expect(find.text('Заметка сохранена'), findsOneWidget);
        expect(find.text('Диплом (черновик)'), findsOneWidget);
        expect(find.byIcon(Icons.push_pin), findsOneWidget);
        // The tags of the card (the tag bar has the same words as buttons).
        final card = find.byType(NoteTile);
        expect(
          find.descendant(of: card, matching: find.text('#диплом')),
          findsOneWidget,
        );
        expect(
          find.descendant(of: card, matching: find.text('#идеи')),
          findsOneWidget,
        );
      },
    );

    testWidgets('should_keep_an_unpinned_note_without_tags_as_it_is', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(7, title: 'Список', content: 'Хлеб')]);
      await openNote(tester, api, 7);

      await typeInto(tester, NoteForm.contentField, 'Хлеб, молоко');
      await save(tester);

      final sent = api.updated.single.draft;
      expect(sent.content, 'Хлеб, молоко');
      expect(sent.pinned, isFalse);
      expect(sent.tags, isEmpty);
      expect(sent.courseId, isNull);
    });

    testWidgets('should_send_the_tags_and_the_pin_the_student_changed', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(7, pinned: true, tags: const ['диплом', 'идеи']),
      ]);
      await openNote(tester, api, 7);

      await typeInto(tester, NoteForm.tagsField, 'идеи, #План');
      await tester.tap(find.byKey(NoteForm.pinSwitch));
      await tester.pump();
      expect(pinned(tester), isFalse);
      await save(tester);

      final sent = api.updated.single.draft;
      expect(sent.tags, ['идеи', 'план']);
      expect(sent.pinned, isFalse);
      expect(find.byIcon(Icons.push_pin), findsNothing);
    });

    testWidgets('should_remove_all_tags_when_the_field_is_cleared', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(7, tags: const ['диплом', 'идеи']),
      ]);
      await openNote(tester, api, 7);

      await typeInto(tester, NoteForm.tagsField, '');
      await save(tester);

      expect(api.updated.single.draft.tags, isEmpty);
      expect(api.notes.firstWhere((n) => n.id == 7).tags, isEmpty);
    });

    testWidgets('should_show_a_spinner_and_block_the_form_while_saving', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(7, title: 'Диплом')])
        ..updateGate = Completer<void>();
      await openNote(tester, api, 7);

      await tap(tester, NoteForm.saveButton);
      await tester.pump();
      await tap(tester, NoteForm.saveButton);
      await tester.pump();

      expect(inSaveButton, findsOneWidget);
      expect(api.updated, hasLength(1));
      expect(
        tester.widget<TextFormField>(find.byKey(NoteForm.titleField)).enabled,
        isFalse,
      );
      expect(
        tester.widget<SwitchListTile>(find.byKey(NoteForm.pinSwitch)).onChanged,
        isNull,
      );

      api.updateGate!.complete();
      await settle(tester);
      await transition(tester);

      expect(find.byType(NoteEditorScreen), findsNothing);
      expect(api.updated, hasLength(1));
    });

    testWidgets('should_stay_open_with_the_typed_text_when_saving_fails', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(7, title: 'Диплом')])
        ..updateError = const ApiException(message: 'Сервер не отвечает');
      await openNote(tester, api, 7);

      await typeInto(tester, NoteForm.titleField, 'Новое название');
      await save(tester);

      expect(find.text('Сервер не отвечает'), findsOneWidget);
      expect(find.byType(NoteEditorScreen), findsOneWidget);
      expect(textIn(tester, NoteForm.titleField), 'Новое название');
      expect(inSaveButton, findsNothing);
    });
  });

  group('delete', () {
    testWidgets('should_ask_before_deleting_and_name_the_note', (tester) async {
      final api = FakeNotesApi([noteOf(7, title: 'Диплом')]);
      await openNote(tester, api, 7);

      await tap(tester, NoteForm.deleteButton);
      await transition(tester);

      expect(find.text('Удалить заметку?'), findsOneWidget);
      expect(
        find.text(
          'Заметка «Диплом» будет удалена без возможности восстановления.',
        ),
        findsOneWidget,
      );
      expect(api.deleted, isEmpty);
    });

    testWidgets('should_keep_the_note_when_the_dialog_is_cancelled', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(7, title: 'Диплом')]);
      await openNote(tester, api, 7);
      await tap(tester, NoteForm.deleteButton);
      await transition(tester);

      await tester.tap(find.text('Отмена'));
      await transition(tester);

      expect(find.text('Удалить заметку?'), findsNothing);
      expect(find.byType(NoteEditorScreen), findsOneWidget);
      expect(api.deleted, isEmpty);
      expect(api.notes, hasLength(1));
    });

    testWidgets('should_delete_after_confirmation_and_return_to_the_list', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(7, title: 'Диплом'),
        noteOf(8, title: 'Покупки'),
      ]);
      await openNote(tester, api, 7);
      await tap(tester, NoteForm.deleteButton);
      await transition(tester);

      await tester.tap(find.byKey(NoteForm.confirmDeleteButton));
      await transition(tester);
      await settle(tester);

      expect(api.deleted, [7]);
      expect(find.byType(NoteEditorScreen), findsNothing);
      expect(find.text('Заметка удалена'), findsOneWidget);
      expect(find.text('Диплом'), findsNothing);
      expect(find.text('Покупки'), findsOneWidget);
    });

    testWidgets('should_show_the_empty_list_when_the_last_note_is_deleted', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(7)]);
      await openNote(tester, api, 7);
      await tap(tester, NoteForm.deleteButton);
      await transition(tester);

      await tester.tap(find.byKey(NoteForm.confirmDeleteButton));
      await transition(tester);
      await settle(tester);

      expect(find.byType(NoteTile), findsNothing);
      expect(find.text('Заметок пока нет'), findsOneWidget);
    });

    testWidgets('should_show_a_spinner_and_block_the_form_while_deleting', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(7)])..deleteGate = Completer<void>();
      await openNote(tester, api, 7);
      await tap(tester, NoteForm.deleteButton);
      await transition(tester);

      await tester.tap(find.byKey(NoteForm.confirmDeleteButton));
      await transition(tester);

      expect(
        find.descendant(
          of: find.byKey(NoteForm.deleteButton),
          matching: find.byType(CircularProgressIndicator),
        ),
        findsOneWidget,
      );
      expect(
        tester.widget<TextFormField>(find.byKey(NoteForm.titleField)).enabled,
        isFalse,
      );
      expect(api.deleted, [7]);

      api.deleteGate!.complete();
      await settle(tester);
      await transition(tester);

      expect(find.byType(NoteEditorScreen), findsNothing);
    });

    testWidgets('should_stay_open_and_show_the_error_when_delete_fails', (
      tester,
    ) async {
      final api = FakeNotesApi([noteOf(7, title: 'Диплом')])
        ..deleteError = const ApiException(message: 'Сервер не отвечает');
      await openNote(tester, api, 7);
      await tap(tester, NoteForm.deleteButton);
      await transition(tester);

      await tester.tap(find.byKey(NoteForm.confirmDeleteButton));
      await transition(tester);
      await settle(tester);

      expect(find.text('Сервер не отвечает'), findsOneWidget);
      expect(find.byType(NoteEditorScreen), findsOneWidget);
      expect(api.notes, hasLength(1));
      expect(
        tester.widget<TextFormField>(find.byKey(NoteForm.titleField)).enabled,
        isTrue,
      );
    });
  });

  group('layout', () {
    testWidgets('should_fit_a_narrow_phone_with_long_title_text_and_tags', (
      tester,
    ) async {
      final api = FakeNotesApi([
        noteOf(
          7,
          title: 'Очень-длинное-название ' * 8,
          content: 'Очень длинный текст заметки без конца ' * 60,
          pinned: true,
          tags: [for (var i = 0; i < 5; i++) '${'ш' * 29}$i'],
        ),
      ]);

      await openNote(tester, api, 7);

      expect(find.byKey(NoteForm.titleField), findsOneWidget);
      expect(tester.takeException(), isNull);

      // Errors under the fields and the general line must fit as well.
      await typeInto(tester, NoteForm.tagsField, 'ш' * 31);
      api.updateError = const ApiException(
        message: 'Очень длинное сообщение сервера об ошибке сохранения заметки',
      );
      await tap(tester, NoteForm.saveButton);
      await settle(tester);

      expect(find.text(NoteTags.problem), findsOneWidget);
      expect(tester.takeException(), isNull);
    });

    testWidgets('should_fit_a_narrow_phone_when_the_keyboard_is_open', (
      tester,
    ) async {
      await openNew(tester, FakeNotesApi());
      // 300 logical px of keyboard on a 740 px phone.
      tester.view.viewInsets = const FakeViewPadding(bottom: 600);
      addTearDown(tester.view.resetViewInsets);

      await tester.tap(find.byKey(NoteForm.titleField));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));

      expect(tester.takeException(), isNull);
      // The form is a list: «Сохранить» is reachable by scrolling.
      await tester.scrollUntilVisible(
        find.byKey(NoteForm.saveButton),
        100,
        scrollable: find
            .ancestor(
              of: find.byKey(NoteForm.titleField),
              matching: find.byType(Scrollable),
            )
            .first,
      );
      await tester.pump();
      expect(find.byKey(NoteForm.saveButton), findsOneWidget);
      expect(tester.takeException(), isNull);
    });
  });
}
