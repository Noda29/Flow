import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/widgets/flow_button.dart';
import '../../application/notes_providers.dart';

/// «Все» and one `#тег` button for each tag of the user's notes; the chosen
/// tag keeps only the notes with it. The bar scrolls sideways and is not
/// shown while there are no tags (or while they have not loaded).
class NoteTagBar extends ConsumerWidget {
  const NoteTagBar({super.key});

  static const Key barKey = Key('notes.tags');
  static const Key allKey = Key('notes.tag.all');
  static Key tagKey(String tag) => Key('notes.tag.$tag');

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final loaded = ref.watch(noteTagsProvider).value ?? const <String>[];
    final selected = ref.watch(notesFilterProvider.select((f) => f.tag));
    // The chosen tag stays on the bar even if its last note has just changed.
    final tags = [
      ...loaded,
      if (selected != null && !loaded.contains(selected)) selected,
    ]..sort();
    if (tags.isEmpty) return const SizedBox.shrink();

    void choose(String? tag) =>
        ref.read(notesFilterProvider.notifier).setTag(tag);

    return SizedBox(
      height: 48,
      child: ListView.separated(
        key: barKey,
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 8),
        itemCount: tags.length + 1,
        separatorBuilder: (_, _) => const SizedBox(width: 8),
        itemBuilder: (context, index) {
          final tag = index == 0 ? null : tags[index - 1];
          final isSelected = tag == selected;
          return Semantics(
            selected: isSelected,
            child: FlowButton(
              key: tag == null ? allKey : tagKey(tag),
              label: tag == null ? 'Все' : '#$tag',
              size: FlowButtonSize.sm,
              variant: isSelected
                  ? FlowButtonVariant.primary
                  : FlowButtonVariant.outline,
              onPressed: () => choose(tag),
            ),
          );
        },
      ),
    );
  }
}
