import 'package:flow_mobile/features/feed/application/paged_items.dart';
import 'package:flow_mobile/features/feed/data/models/feed_post.dart';
import 'package:flutter_test/flutter_test.dart';

FeedPost _post(int id, {int likes = 0}) => FeedPost(
  id: id,
  authorId: 5,
  authorName: 'Айдар',
  body: 'П$id',
  likes: likes,
);

PagedItems<FeedPost> _page(
  List<FeedPost> items, {
  int page = 0,
  int size = 20,
  int? total,
}) => PagedItems(
  items: items,
  page: page,
  size: size,
  total: total ?? items.length,
);

void main() {
  group('hasNext', () {
    test('should_be_true_while_the_server_has_more_than_is_loaded', () {
      final page = _page([_post(1), _post(2)], size: 2, total: 5);

      expect(page.hasNext, isTrue);
    });

    test('should_be_false_when_everything_is_loaded', () {
      final page = _page([_post(1), _post(2)], size: 2, total: 2);

      expect(page.hasNext, isFalse);
    });

    test('should_be_false_for_an_item_added_by_the_student_at_the_end', () {
      // 50 comments fill the first page; the student writes the 51st, which
      // is shown at once: the list is longer than its last page promised.
      final loaded = _page([for (var i = 1; i <= 50; i++) _post(i)], size: 50);

      final withMine = loaded.withAdded(_post(51));

      expect(withMine.items, hasLength(51));
      expect(withMine.total, 51);
      expect(withMine.hasNext, isFalse);
    });

    test('should_be_false_when_the_last_page_was_read_but_shifted', () {
      // The server counts 46, a page moved while it was read and one item
      // came twice: 44 are shown after the doubles were dropped, but the
      // third page of 20 was the last one.
      final page = _page(
        [for (var i = 1; i <= 44; i++) _post(i)],
        page: 2,
        size: 20,
        total: 46,
      );

      expect(page.hasNext, isFalse);
    });
  });

  group('appended', () {
    test('should_glue_the_next_page_to_the_end', () {
      final first = _page([_post(1), _post(2)], size: 2, total: 4);

      final both = first.appended([_post(3), _post(4)], page: 1, total: 4);

      expect(both.items.map((p) => p.id), [1, 2, 3, 4]);
      expect(both.page, 1);
      expect(both.hasNext, isFalse);
    });

    test('should_drop_what_is_on_screen_already', () {
      // Somebody published meanwhile: the last post of page 0 is the first
      // one of page 1 now.
      final first = _page([_post(1), _post(2)], size: 2, total: 4);

      final both = first.appended([_post(2), _post(3)], page: 1, total: 5);

      expect(both.items.map((p) => p.id), [1, 2, 3]);
      expect(both.total, 5);
    });

    test('should_clear_the_loading_flag_and_the_error', () {
      final failed = _page(
        [_post(1)],
        size: 1,
        total: 2,
      ).copyWith(loadingMore: true, loadMoreError: 'Нет сети');

      final next = failed.appended([_post(2)], page: 1, total: 2);

      expect(next.loadingMore, isFalse);
      expect(next.loadMoreError, isNull);
    });
  });

  group('without', () {
    test('should_remove_the_item_and_count_one_less_on_the_server', () {
      final page = _page([_post(1), _post(2), _post(3)]);

      final next = page.without(2);

      expect(next.items.map((p) => p.id), [1, 3]);
      expect(next.total, 2);
    });

    test('should_return_the_same_list_when_the_item_is_not_there', () {
      final page = _page([_post(1)]);

      expect(identical(page.without(9), page), isTrue);
    });
  });

  group('mapItem', () {
    test('should_change_only_the_item_asked_for', () {
      final page = _page([_post(1), _post(2), _post(3)]);

      final next = page.mapItem(2, (p) => p.copyWith(likes: 9));

      expect(next.items.map((p) => p.likes), [0, 9, 0]);
      expect(page.items[1].likes, 0, reason: 'the old list is not touched');
    });

    test('should_return_the_same_list_when_nothing_changes', () {
      final page = _page([_post(1)]);

      expect(identical(page.mapItem(1, (p) => p), page), isTrue);
      expect(
        identical(page.mapItem(9, (p) => p.copyWith(likes: 1)), page),
        isTrue,
      );
    });
  });
}
