import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/calendar_providers.dart';
import '../../data/models/calendar_item.dart';
import '../calendar_format.dart';
import 'confirm_delete_dialog.dart';

/// What the student chose in the details of an event.
enum EventDetailsResult { edit, deleted }

/// Opens a row of the calendar in full. Null when it was just closed.
Future<EventDetailsResult?> showEventDetailsSheet(
  BuildContext context,
  CalendarItem item,
) => showModalBottomSheet<EventDetailsResult>(
  context: context,
  isScrollControlled: true,
  useSafeArea: true,
  backgroundColor: AppColors.surface,
  shape: const RoundedRectangleBorder(
    borderRadius: BorderRadius.vertical(top: Radius.circular(AppRadii.card)),
  ),
  builder: (_) => EventDetailsSheet(item: item),
);

/// The title, the time and (for an event) the whole description. The
/// student's own events can be changed or deleted from here.
class EventDetailsSheet extends ConsumerStatefulWidget {
  const EventDetailsSheet({super.key, required this.item});

  static const Key descriptionText = Key('eventDetails.description');
  static const Key editButton = Key('eventDetails.edit');
  static const Key deleteButton = Key('eventDetails.delete');

  final CalendarItem item;

  @override
  ConsumerState<EventDetailsSheet> createState() => _EventDetailsSheetState();
}

class _EventDetailsSheetState extends ConsumerState<EventDetailsSheet> {
  bool _deleting = false;
  String? _error;

  Future<void> _delete() async {
    final item = widget.item;
    final confirmed = await confirmDelete(
      context,
      title: 'Удалить событие?',
      message: 'Событие «${item.title}» будет удалено.',
    );
    if (!confirmed || !mounted) return;
    final navigator = Navigator.of(context);
    setState(() {
      _deleting = true;
      _error = null;
    });
    try {
      await ref.read(calendarActionsProvider).delete(item.sourceId);
      navigator.pop(EventDetailsResult.deleted);
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _deleting = false;
        _error = ApiException.messageOf(
          error,
          fallback: 'Не удалось удалить событие',
        );
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final item = widget.item;
    final text = Theme.of(context).textTheme;
    final description = item.description;

    return SingleChildScrollView(
      padding: const EdgeInsets.fromLTRB(16, 20, 16, 16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        mainAxisSize: MainAxisSize.min,
        children: [
          Align(
            alignment: Alignment.centerLeft,
            child: FlowBadge(label: kindLabel(item), tone: kindTone(item)),
          ),
          const SizedBox(height: 12),
          Text(item.title, style: text.titleLarge),
          const SizedBox(height: 12),
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Icon(
                Icons.schedule_outlined,
                size: 18,
                color: AppColors.mutedForeground,
              ),
              const SizedBox(width: 8),
              Expanded(child: Text(formatWhenLong(item))),
            ],
          ),
          // Only events have a description; for a lesson or a deadline the
          // section would be an empty promise.
          if (item.isEvent) ...[
            const SizedBox(height: 16),
            Text(
              'Описание',
              style: text.labelLarge?.copyWith(
                color: AppColors.mutedForeground,
              ),
            ),
            const SizedBox(height: 4),
            if (description != null)
              Text(description, key: EventDetailsSheet.descriptionText)
            else
              Text(
                'Описание не добавлено',
                key: EventDetailsSheet.descriptionText,
                style: text.bodyMedium?.copyWith(
                  color: AppColors.mutedForeground,
                ),
              ),
          ],
          if (_error != null) ...[
            const SizedBox(height: 12),
            Semantics(
              liveRegion: true,
              child: Text(
                _error!,
                style: text.bodySmall?.copyWith(color: AppColors.danger),
              ),
            ),
          ],
          if (item.isPersonalEvent) ...[
            const SizedBox(height: 20),
            Row(
              children: [
                Expanded(
                  child: FlowButton(
                    key: EventDetailsSheet.editButton,
                    label: 'Изменить',
                    icon: Icons.edit_outlined,
                    variant: FlowButtonVariant.outline,
                    expand: true,
                    onPressed: _deleting
                        ? null
                        : () =>
                              Navigator.of(context)
                                  .pop(EventDetailsResult.edit),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: FlowButton(
                    key: EventDetailsSheet.deleteButton,
                    label: 'Удалить',
                    icon: Icons.delete_outline,
                    variant: FlowButtonVariant.soft,
                    loading: _deleting,
                    expand: true,
                    onPressed: _delete,
                  ),
                ),
              ],
            ),
          ],
        ],
      ),
    );
  }
}
