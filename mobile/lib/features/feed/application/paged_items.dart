import 'dart:math' as math;

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/api/page_response.dart';
import '../data/models/identified.dart';

/// The loaded part of a list the server hands out page by page, and what is
/// in flight. The feed and the comments under a post are both such lists.
class PagedItems<T extends Identified> {
  const PagedItems({
    required this.items,
    required this.page,
    required this.size,
    required this.total,
    this.loadingMore = false,
    this.loadMoreError,
  });

  final List<T> items;

  /// The last page that was read (the first one is 0).
  final int page;
  final int size;

  /// How many items the server has.
  final int total;
  final bool loadingMore;

  /// Error of the last «Показать ещё»; the loaded items stay on screen.
  final String? loadMoreError;

  /// Whether the server has more than is loaded. Both counts are checked: a
  /// comment written by the student is added to a list that is loaded to its
  /// end (the list is then longer than its last page promised), and a page
  /// that shifted while it was read can leave the list shorter than [total].
  bool get hasNext => items.length < total && (page + 1) * size < total;

  PagedItems<T> copyWith({
    List<T>? items,
    int? page,
    int? total,
    bool? loadingMore,
    String? loadMoreError,
    bool clearLoadMoreError = false,
  }) => PagedItems<T>(
    items: items ?? this.items,
    page: page ?? this.page,
    size: size,
    total: total ?? this.total,
    loadingMore: loadingMore ?? this.loadingMore,
    loadMoreError: clearLoadMoreError
        ? null
        : (loadMoreError ?? this.loadMoreError),
  );

  /// The next page glued to the end. What is on screen already is dropped
  /// from it: somebody publishing meanwhile pushes the last item of the
  /// previous page onto the next one.
  PagedItems<T> appended(
    List<T> more, {
    required int page,
    required int total,
  }) {
    final known = {for (final item in items) item.id};
    return copyWith(
      items: [...items, ...more.where((item) => !known.contains(item.id))],
      page: page,
      total: total,
      loadingMore: false,
      clearLoadMoreError: true,
    );
  }

  /// An item the student just created on the server, at the end.
  PagedItems<T> withAdded(T item) =>
      copyWith(items: [...items, item], total: total + 1);

  /// Without the item [id] (the server has one less now). The same list when
  /// the item is not here.
  PagedItems<T> without(int id) {
    if (!items.any((item) => item.id == id)) return this;
    return copyWith(
      items: items.where((item) => item.id != id).toList(growable: false),
      total: math.max(0, total - 1),
    );
  }

  /// The item [id] changed by [change]. The same list when the item is not
  /// here or [change] returns the item as it was.
  PagedItems<T> mapItem(int id, T Function(T item) change) {
    final index = items.indexWhere((item) => item.id == id);
    if (index < 0) return this;
    final changed = change(items[index]);
    if (identical(changed, items[index])) return this;
    return copyWith(items: [...items]..[index] = changed);
  }
}

/// A list read page by page: the first page on build, the next ones on
/// [loadMore], and the commands that change it without reading it again.
///
/// A reload (the screen asks again, a post was published) makes Riverpod 3
/// create a new notifier and `ref.mounted` of the old one turns false, so a
/// late answer of the old one is dropped. [refresh] and [reloadLoaded] do the
/// same for a call that is still on its way, with a counter.
abstract class PagedNotifier<T extends Identified>
    extends AsyncNotifier<PagedItems<T>> {
  /// Asks the server for page [page] of [size] items.
  Future<PageResponse<T>> fetchPage(int page, int size);

  /// How many items the first page asks for.
  int get pageSize;

  int _epoch = 0;

  PagedItems<T> _first(PageResponse<T> result) => PagedItems<T>(
    items: result.items,
    page: 0,
    size: result.size > 0 ? result.size : pageSize,
    total: result.total,
  );

  @override
  Future<PagedItems<T>> build() async => _first(await fetchPage(0, pageSize));

  /// What is loaded, or null before the first answer.
  PagedItems<T>? get loaded => state.hasValue ? state.requireValue : null;

  /// Reads the first page again and shows only it (pull to refresh). The list
  /// on screen stays when the server does not answer. Returns whether it did.
  Future<bool> refresh() async {
    _epoch++;
    try {
      final first = _first(await fetchPage(0, pageSize));
      if (!ref.mounted) return false;
      state = AsyncData(first);
      return true;
    } catch (_) {
      return false;
    }
  }

  /// Appends the next page («Показать ещё»). A second call while the first is
  /// in flight is ignored; on an error the loaded items stay.
  Future<void> loadMore() async {
    final current = loaded;
    if (current == null ||
        state.isLoading ||
        !current.hasNext ||
        current.loadingMore) {
      return;
    }
    final epoch = _epoch;
    state = AsyncData(
      current.copyWith(loadingMore: true, clearLoadMoreError: true),
    );
    try {
      final page = current.page + 1;
      final next = await fetchPage(page, current.size);
      if (!ref.mounted || epoch != _epoch) return;
      state = AsyncData(
        (loaded ?? current).appended(next.items, page: page, total: next.total),
      );
    } catch (error) {
      if (!ref.mounted || epoch != _epoch) return;
      state = AsyncData(
        (loaded ?? current).copyWith(
          loadingMore: false,
          loadMoreError: ApiException.messageOf(
            error,
            fallback: 'Не удалось загрузить ещё',
          ),
        ),
      );
    }
  }

  /// Replaces what is loaded with what [edit] makes of it. Does nothing while
  /// the list is not there or is being read again from the start.
  void change(PagedItems<T> Function(PagedItems<T> current) edit) {
    final current = loaded;
    if (current == null || state.isLoading) return;
    final next = edit(current);
    if (!identical(next, current)) state = AsyncData(next);
  }

  /// Reads every page that is on screen again. After an item is removed the
  /// pages of the server shift by one, so the next page would skip an item;
  /// this puts the list right. The list on screen stays when it fails.
  Future<void> reloadLoaded() async {
    final current = loaded;
    if (current == null) return;
    final epoch = ++_epoch;
    try {
      final items = <T>[];
      var total = current.total;
      var last = 0;
      for (var page = 0; page <= current.page; page++) {
        final result = await fetchPage(page, current.size);
        items.addAll(result.items);
        total = result.total;
        last = page;
        if (result.items.isEmpty) break;
      }
      if (!ref.mounted || epoch != _epoch) return;
      final known = <int>{};
      state = AsyncData(
        PagedItems<T>(
          items: items.where((item) => known.add(item.id)).toList(),
          page: last,
          size: current.size,
          total: total,
        ),
      );
    } catch (_) {
      // The list on screen stays as it is; a pull to refresh reads it again.
    }
  }
}
