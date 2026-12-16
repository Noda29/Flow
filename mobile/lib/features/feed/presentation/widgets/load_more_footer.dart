import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/paged_items.dart';
import '../../data/models/identified.dart';

/// «Показать ещё» under a list; its error stays above the button. Shows
/// nothing when the whole list is loaded.
class LoadMoreFooter<T extends Identified> extends StatelessWidget {
  const LoadMoreFooter({
    super.key,
    required this.page,
    required this.onLoad,
    this.buttonKey,
  });

  final PagedItems<T> page;
  final VoidCallback onLoad;

  /// The key of the button, for tests.
  final Key? buttonKey;

  @override
  Widget build(BuildContext context) {
    if (!page.hasNext) return const SizedBox.shrink();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (page.loadMoreError != null)
          Padding(
            padding: const EdgeInsets.only(bottom: 8),
            child: Text(
              page.loadMoreError!,
              textAlign: TextAlign.center,
              style: Theme.of(context).textTheme.bodySmall
                  ?.copyWith(color: AppColors.danger),
            ),
          ),
        FlowButton(
          key: buttonKey,
          label: page.loadMoreError != null ? 'Повторить' : 'Показать ещё',
          variant: FlowButtonVariant.soft,
          loading: page.loadingMore,
          expand: true,
          onPressed: onLoad,
        ),
      ],
    );
  }
}
