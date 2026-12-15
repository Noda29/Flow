import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/widgets/async_state_view.dart';

/// Loading / empty / error / data of a card, like core [AsyncStateView], but
/// old data never hides a newer state (Riverpod keeps the previous value in
/// AsyncLoading and AsyncError):
/// * reload after a parameter change (`isReloading`) → skeleton, the old
///   data belongs to other parameters;
/// * refresh with the same parameters (`isRefreshing`) → data plus a thin
///   progress bar;
/// * error, also after a refresh → ErrorView with «Повторить».
///
/// Lives in the feature because `core/` is frozen in feature branches.
class FreshStateView<T> extends StatelessWidget {
  const FreshStateView({
    super.key,
    required this.value,
    required this.data,
    required this.loading,
    this.isEmpty,
    this.emptyTitle = 'Здесь пока пусто',
    this.emptyMessage,
    this.emptyIcon = Icons.inbox_outlined,
    this.onRetry,
  });

  static const Key refreshingKey = Key('assistant.refreshing');

  final AsyncValue<T> value;
  final Widget Function(T data) data;
  final Widget loading;
  final bool Function(T data)? isEmpty;
  final String emptyTitle;
  final String? emptyMessage;
  final IconData emptyIcon;
  final VoidCallback? onRetry;

  @override
  Widget build(BuildContext context) {
    if (value.isLoading) {
      if (!value.hasValue || value.isReloading) return loading;
      return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          const LinearProgressIndicator(key: refreshingKey, minHeight: 2),
          const SizedBox(height: 8),
          _content(value.requireValue),
        ],
      );
    }
    if (value.hasError) {
      return ErrorView(
        message: ApiException.messageOf(
          value.error,
          fallback: 'Не удалось загрузить данные',
        ),
        onRetry: onRetry,
      );
    }
    if (value.hasValue) return _content(value.requireValue);
    return loading;
  }

  Widget _content(T current) {
    if (isEmpty?.call(current) ?? false) {
      return EmptyView(
        title: emptyTitle,
        message: emptyMessage,
        icon: emptyIcon,
      );
    }
    return data(current);
  }
}
