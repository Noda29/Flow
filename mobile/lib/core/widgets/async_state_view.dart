import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../api/api_exception.dart';
import '../theme/app_colors.dart';
import 'flow_button.dart';

/// The three mandatory screen states (CLAUDE.md): loading, empty and error.
///
/// ```dart
/// final tasks = ref.watch(myTasksProvider);
/// return AsyncStateView<List<Task>>(
///   value: tasks,
///   isEmpty: (list) => list.isEmpty,
///   emptyTitle: 'Задач пока нет',
///   onRetry: () => ref.invalidate(myTasksProvider),
///   data: (list) => TaskList(list),
/// );
/// ```
///
/// Note for widget tests: the loading skeleton pulses forever, so use
/// `tester.pump()` (not `pumpAndSettle()`) while a provider is loading.
class AsyncStateView<T> extends StatelessWidget {
  const AsyncStateView({
    super.key,
    required this.value,
    required this.data,
    this.isEmpty,
    this.emptyTitle = 'Здесь пока пусто',
    this.emptyMessage,
    this.emptyIcon = Icons.inbox_outlined,
    this.onRetry,
    this.loading,
  });

  final AsyncValue<T> value;
  final Widget Function(T data) data;

  /// When it returns true, the empty state is shown instead of [data].
  final bool Function(T data)? isEmpty;
  final String emptyTitle;
  final String? emptyMessage;
  final IconData emptyIcon;

  /// «Повторить» on the error state; usually `ref.invalidate(provider)`.
  final VoidCallback? onRetry;

  /// Custom skeleton; defaults to [LoadingView].
  final Widget? loading;

  @override
  Widget build(BuildContext context) {
    // Data first: on refresh the old data stays on screen instead of a skeleton.
    if (value.hasValue) {
      final current = value.requireValue;
      if (isEmpty?.call(current) ?? false) {
        return EmptyView(
          title: emptyTitle,
          message: emptyMessage,
          icon: emptyIcon,
        );
      }
      return data(current);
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
    return loading ?? const LoadingView();
  }
}

/// A pulsing violet placeholder block (`Skeleton`).
class Skeleton extends StatefulWidget {
  const Skeleton({super.key, this.height = 16, this.width, this.radius});

  final double height;
  final double? width;
  final BorderRadius? radius;

  @override
  State<Skeleton> createState() => _SkeletonState();
}

class _SkeletonState extends State<Skeleton>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 900),
    lowerBound: 0.45,
    upperBound: 1,
  )..repeat(reverse: true);

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return FadeTransition(
      opacity: _controller,
      child: Container(
        height: widget.height,
        width: widget.width,
        decoration: BoxDecoration(
          color: AppColors.primarySoft,
          borderRadius: widget.radius ?? AppRadii.controlRadius,
        ),
      ),
    );
  }
}

/// A few skeleton rows in place of a list (`ListSkeleton`).
class LoadingView extends StatelessWidget {
  const LoadingView({super.key, this.rows = 4, this.rowHeight = 64});

  final int rows;
  final double rowHeight;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      label: 'Загрузка',
      child: ListView.separated(
        padding: const EdgeInsets.all(16),
        physics: const NeverScrollableScrollPhysics(),
        itemCount: rows,
        separatorBuilder: (_, _) => const SizedBox(height: 12),
        itemBuilder: (_, _) => Skeleton(height: rowHeight),
      ),
    );
  }
}

/// Icon in a violet circle, short title and a hint (`EmptyState`).
class EmptyView extends StatelessWidget {
  const EmptyView({
    super.key,
    required this.title,
    this.message,
    this.icon = Icons.inbox_outlined,
    this.action,
  });

  final String title;
  final String? message;
  final IconData icon;
  final Widget? action;

  @override
  Widget build(BuildContext context) {
    return _CenteredState(
      icon: icon,
      iconColor: AppColors.primary,
      iconBackground: AppColors.primarySoft,
      title: title,
      message: message,
      action: action,
    );
  }
}

/// Red icon, message and «Повторить» (`ErrorState`).
class ErrorView extends StatelessWidget {
  const ErrorView({
    super.key,
    this.message = 'Не удалось загрузить данные',
    this.onRetry,
  });

  final String message;
  final VoidCallback? onRetry;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      liveRegion: true,
      child: _CenteredState(
        icon: Icons.error_outline,
        iconColor: AppColors.danger,
        iconBackground: AppColors.dangerSoft,
        title: message,
        action: onRetry == null
            ? null
            : FlowButton(
                label: 'Повторить',
                icon: Icons.refresh,
                variant: FlowButtonVariant.soft,
                size: FlowButtonSize.sm,
                onPressed: onRetry,
              ),
      ),
    );
  }
}

class _CenteredState extends StatelessWidget {
  const _CenteredState({
    required this.icon,
    required this.iconColor,
    required this.iconBackground,
    required this.title,
    this.message,
    this.action,
  });

  final IconData icon;
  final Color iconColor;
  final Color iconBackground;
  final String title;
  final String? message;
  final Widget? action;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Center(
      child: SingleChildScrollView(
        padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 32),
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 320),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              DecoratedBox(
                decoration: BoxDecoration(
                  color: iconBackground,
                  shape: BoxShape.circle,
                ),
                child: Padding(
                  padding: const EdgeInsets.all(12),
                  child: Icon(icon, color: iconColor, size: 24),
                ),
              ),
              const SizedBox(height: 12),
              Text(title, style: text.titleSmall, textAlign: TextAlign.center),
              if (message != null) ...[
                const SizedBox(height: 4),
                Text(
                  message!,
                  style: text.bodySmall,
                  textAlign: TextAlign.center,
                ),
              ],
              if (action != null) ...[const SizedBox(height: 12), action!],
            ],
          ),
        ),
      ),
    );
  }
}
