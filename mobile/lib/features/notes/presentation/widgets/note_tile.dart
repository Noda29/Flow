import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../application/notes_providers.dart';
import '../../data/models/note_summary.dart';
import '../note_format.dart';
import 'note_snack_bar.dart';

/// A note in the list: title, date of the last edit, the start of the text and
/// the tags. Tapping the card opens the editor; the pin button pins or
/// unpins the note without opening it.
class NoteTile extends ConsumerStatefulWidget {
  const NoteTile({super.key, required this.note, required this.onOpen});

  static Key pinKey(int noteId) => Key('note.pin.$noteId');

  final NoteSummary note;
  final VoidCallback onOpen;

  @override
  ConsumerState<NoteTile> createState() => _NoteTileState();
}

class _NoteTileState extends ConsumerState<NoteTile> {
  bool _busy = false;

  Future<void> _togglePin() async {
    final messenger = ScaffoldMessenger.of(context);
    setState(() => _busy = true);
    try {
      final pinned = await ref
          .read(noteActionsProvider)
          .togglePin(widget.note.id);
      showNoteMessage(
        messenger,
        pinned ? 'Заметка закреплена' : 'Заметка откреплена',
      );
    } catch (error) {
      showNoteMessage(
        messenger,
        ApiException.messageOf(
          error,
          fallback: 'Не удалось изменить закрепление',
        ),
      );
    } finally {
      // The list may have reloaded and dropped this tile meanwhile.
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final note = widget.note;
    final text = Theme.of(context).textTheme;
    final updatedAt = note.updatedAt;

    final card = FlowCard(
      onTap: widget.onOpen,
      padding: const EdgeInsets.fromLTRB(16, 8, 4, 14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: Padding(
                  padding: const EdgeInsets.only(top: 8),
                  child: Text(
                    note.title,
                    style: text.titleSmall,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
              ),
              if (updatedAt != null)
                Padding(
                  padding: const EdgeInsets.only(top: 10, left: 8),
                  child: Text(formatDayMonth(updatedAt), style: text.bodySmall),
                ),
              IconButton(
                key: NoteTile.pinKey(note.id),
                tooltip: note.pinned ? 'Открепить' : 'Закрепить',
                visualDensity: VisualDensity.compact,
                icon: _busy
                    ? const SizedBox.square(
                        dimension: 18,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : Icon(
                        note.pinned ? Icons.push_pin : Icons.push_pin_outlined,
                        size: 20,
                        color: note.pinned
                            ? AppColors.primary
                            : AppColors.mutedForeground,
                      ),
                onPressed: _busy ? null : _togglePin,
              ),
            ],
          ),
          if (note.preview.isNotEmpty)
            Padding(
              padding: const EdgeInsets.only(right: 12),
              child: Text(
                note.preview,
                style: text.bodyMedium,
                maxLines: 3,
                overflow: TextOverflow.ellipsis,
              ),
            ),
          if (note.tags.isNotEmpty)
            Padding(
              padding: const EdgeInsets.only(top: 10, right: 12),
              child: Wrap(
                spacing: 6,
                runSpacing: 6,
                children: [
                  for (final tag in note.tags) FlowBadge(label: '#$tag'),
                ],
              ),
            ),
        ],
      ),
    );
    // A screen reader calls the card a button: FlowCard itself does not say
    // that it can be pressed.
    return Semantics(container: true, button: true, child: card);
  }
}
