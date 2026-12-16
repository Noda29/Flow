import 'package:material_ui/material_ui.dart';

import '../../data/models/feed_scope.dart';

/// «Все» / «Подписки»: whose posts the feed shows.
class FeedScopeBar extends StatelessWidget {
  const FeedScopeBar({
    super.key,
    required this.scope,
    required this.onSelected,
  });

  static Key keyOf(FeedScope scope) => Key('feed.scope.${scope.name}');

  final FeedScope scope;
  final ValueChanged<FeedScope> onSelected;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 4),
      child: Row(
        children: [
          for (final option in FeedScope.values)
            Padding(
              padding: const EdgeInsets.only(right: 8),
              child: ChoiceChip(
                key: keyOf(option),
                label: Text(option.label),
                selected: option == scope,
                onSelected: (_) => onSelected(option),
              ),
            ),
        ],
      ),
    );
  }
}
