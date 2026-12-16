import 'package:flow_mobile/features/notes/data/models/note.dart';
import 'package:flow_mobile/features/notes/data/models/note_draft.dart';
import 'package:flow_mobile/features/notes/data/models/note_summary.dart';
import 'package:flow_mobile/features/notes/data/models/note_tags.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('NoteSummary', () {
    test('should_parse_every_field_when_the_note_is_full', () {
      final note = NoteSummary.fromJson({
        'id': 7,
        'title': 'Идеи для диплома',
        'preview': 'Тема: рекомендательная система',
        'courseId': 3,
        'pinned': true,
        'tags': ['диплом', 'идеи'],
        'updatedAt': '2026-12-15T10:30:00Z',
      });

      expect(note.id, 7);
      expect(note.title, 'Идеи для диплома');
      expect(note.preview, 'Тема: рекомендательная система');
      expect(note.courseId, 3);
      expect(note.pinned, isTrue);
      expect(note.tags, ['диплом', 'идеи']);
      expect(note.updatedAt, DateTime.utc(2026, 12, 15, 10, 30).toLocal());
    });

    test('should_use_defaults_when_optional_fields_are_missing', () {
      final note = NoteSummary.fromJson({'id': 1, 'title': 'Без текста'});

      expect(note.preview, '');
      expect(note.courseId, isNull);
      expect(note.pinned, isFalse);
      expect(note.tags, isEmpty);
      expect(note.updatedAt, isNull);
    });

    test('should_skip_a_tag_that_is_not_a_string', () {
      final note = NoteSummary.fromJson({
        'id': 1,
        'title': 't',
        'tags': ['диплом', 5, null, 'идеи'],
      });

      expect(note.tags, ['диплом', 'идеи']);
    });

    test('should_sort_the_tags_because_the_server_sends_them_in_any_order', () {
      final note = NoteSummary.fromJson({
        'id': 1,
        'title': 't',
        'tags': ['идеи', 'диплом', 'план'],
      });

      expect(note.tags, ['диплом', 'идеи', 'план']);
      expect(
        Note.fromJson({
          'id': 1,
          'title': 't',
          'tags': ['идеи', 'диплом'],
        }).tags,
        ['диплом', 'идеи'],
      );
    });

    test('should_survive_a_round_trip_through_json', () {
      final original = NoteSummary.fromJson({
        'id': 9,
        'title': 'План',
        'preview': 'Шаг 1',
        'courseId': 2,
        'pinned': true,
        'tags': ['план'],
        'updatedAt': '2026-12-01T08:00:00Z',
      });

      final copy = NoteSummary.fromJson(original.toJson());

      expect(copy.toJson(), original.toJson());
      expect(copy.updatedAt, original.updatedAt);
    });
  });

  group('Note', () {
    final json = {
      'id': 7,
      'title': 'Идеи для диплома',
      'content': 'Тема: рекомендательная система',
      'courseId': 3,
      'pinned': true,
      'tags': ['диплом', 'идеи'],
      'createdAt': '2026-12-10T09:00:00Z',
    };

    test('should_parse_the_whole_note', () {
      final note = Note.fromJson(json);

      expect(note.content, 'Тема: рекомендательная система');
      expect(note.courseId, 3);
      expect(note.pinned, isTrue);
      expect(note.tags, ['диплом', 'идеи']);
      expect(note.createdAt, DateTime.utc(2026, 12, 10, 9).toLocal());
    });

    test('should_read_a_missing_text_as_empty', () {
      final note = Note.fromJson({'id': 1, 'title': 't', 'content': null});

      expect(note.content, '');
    });

    test('should_hand_everything_to_the_form_when_it_becomes_a_draft', () {
      final draft = Note.fromJson(json).toDraft();

      expect(draft.title, 'Идеи для диплома');
      expect(draft.content, 'Тема: рекомендательная система');
      expect(draft.courseId, 3);
      expect(draft.pinned, isTrue);
      expect(draft.tags, ['диплом', 'идеи']);
    });

    test('should_survive_a_round_trip_through_json', () {
      final note = Note.fromJson(json);

      expect(Note.fromJson(note.toJson()).toJson(), note.toJson());
    });
  });

  group('NoteDraft', () {
    test('should_always_send_pin_and_tags_when_the_note_has_neither', () {
      const draft = NoteDraft(title: 'Купить учебник');

      // PUT replaces the whole note: leaving these out would wipe them.
      expect(draft.toJson(), {
        'title': 'Купить учебник',
        'pinned': false,
        'tags': <String>[],
      });
    });

    test('should_send_pin_tags_and_course_when_the_note_has_them', () {
      const draft = NoteDraft(
        title: 'Диплом',
        content: 'Глава 2',
        courseId: 3,
        pinned: true,
        tags: ['диплом', 'идеи'],
      );

      expect(draft.toJson(), {
        'title': 'Диплом',
        'content': 'Глава 2',
        'courseId': 3,
        'pinned': true,
        'tags': ['диплом', 'идеи'],
      });
    });

    test('should_trim_the_text_and_leave_out_a_blank_one', () {
      expect(
        const NoteDraft(title: '  Заголовок  ', content: '  \n  ').toJson(),
        {'title': 'Заголовок', 'pinned': false, 'tags': <String>[]},
      );
      expect(
        const NoteDraft(title: 't', content: '  текст \n').toJson()['content'],
        'текст',
      );
    });

    test('should_keep_the_course_when_other_fields_change', () {
      const draft = NoteDraft(title: 'a', courseId: 3, pinned: true);

      final copy = draft.copyWith(title: 'b', tags: ['x']);

      expect(copy.courseId, 3);
      expect(copy.pinned, isTrue);
      expect(copy.title, 'b');
      expect(copy.tags, ['x']);
    });
  });

  group('NoteTags', () {
    test('should_split_on_commas_and_drop_hash_case_blanks_and_repeats', () {
      expect(NoteTags.parse('Диплом, #Идеи, диплом,, ##План , # '), [
        'диплом',
        'идеи',
        'план',
      ]);
    });

    test('should_return_no_tags_when_the_field_is_empty', () {
      expect(NoteTags.parse(''), isEmpty);
      expect(NoteTags.parse(' , , '), isEmpty);
    });

    test('should_accept_five_tags_of_thirty_characters', () {
      final tags = [for (var i = 0; i < 5; i++) '${'т' * 29}$i'];

      expect(NoteTags.problemWith(tags), isNull);
    });

    test('should_refuse_six_tags', () {
      final tags = [for (var i = 0; i < 6; i++) 'тег$i'];

      expect(NoteTags.problemWith(tags), NoteTags.problem);
    });

    test('should_refuse_a_tag_longer_than_thirty_characters', () {
      expect(NoteTags.problemWith(['т' * 31]), NoteTags.problem);
    });

    test('should_count_tags_after_the_repeats_are_gone', () {
      // Six words, but only five different tags.
      final tags = NoteTags.parse('a, A, b, c, d, e');

      expect(tags, hasLength(5));
      expect(NoteTags.problemWith(tags), isNull);
    });
  });
}
