import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../application/learning_providers.dart';
import '../../application/material_link_opener.dart';
import '../../data/models/learning_models.dart';
import '../widgets/learning_widgets.dart';

/// «Материалы»: links and files of a course, picked with chips.
/// A tap opens the link in the browser (copies it when nothing can open it);
/// adding and deleting materials stays on the web.
class MaterialsTab extends ConsumerStatefulWidget {
  const MaterialsTab({super.key});

  @override
  ConsumerState<MaterialsTab> createState() => _MaterialsTabState();
}

class _MaterialsTabState extends ConsumerState<MaterialsTab> {
  int? _selectedId;

  @override
  Widget build(BuildContext context) {
    return AsyncStateView<List<Course>>(
      value: ref.watch(myCoursesProvider),
      isEmpty: (list) => list.isEmpty,
      emptyTitle: 'Курсов пока нет',
      emptyIcon: Icons.folder_open_outlined,
      onRetry: () => ref.invalidate(myCoursesProvider),
      data: (courses) {
        final selected = courses.firstWhere(
          (c) => c.id == _selectedId,
          orElse: () => courses.first,
        );
        // A teacher may teach one subject to several groups: then the group
        // tells the chips apart.
        final showGroup = courses.map((c) => c.groupCode).toSet().length > 1;
        return Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            SizedBox(
              height: 64,
              child: ListView.separated(
                scrollDirection: Axis.horizontal,
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
                itemCount: courses.length,
                separatorBuilder: (_, _) => const SizedBox(width: 8),
                itemBuilder: (_, i) {
                  final c = courses[i];
                  return ChoiceChip(
                    label: Text(
                      showGroup && c.groupCode != null
                          ? '${c.subjectName} · ${c.groupCode}'
                          : c.subjectName,
                    ),
                    selected: c.id == selected.id,
                    onSelected: (_) => setState(() => _selectedId = c.id),
                  );
                },
              ),
            ),
            Expanded(child: _MaterialList(courseId: selected.id)),
          ],
        );
      },
    );
  }
}

class _MaterialList extends ConsumerWidget {
  const _MaterialList({required this.courseId});

  final int courseId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return AsyncStateView<List<CourseMaterial>>(
      value: ref.watch(materialsProvider(courseId)),
      isEmpty: (list) => list.isEmpty,
      emptyTitle: 'Материалов пока нет',
      emptyMessage: 'Преподаватель добавит ссылки и файлы курса.',
      emptyIcon: Icons.folder_open_outlined,
      onRetry: () => ref.invalidate(materialsProvider(courseId)),
      data: (items) => ListView.separated(
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
        itemCount: items.length,
        separatorBuilder: (_, _) => const SizedBox(height: 8),
        itemBuilder: (context, i) => _MaterialRow(material: items[i]),
      ),
    );
  }
}

class _MaterialRow extends ConsumerWidget {
  const _MaterialRow({required this.material});

  final CourseMaterial material;

  Future<void> _open(BuildContext context, WidgetRef ref) async {
    final messenger = ScaffoldMessenger.of(context);
    if (await ref.read(materialLinkOpenerProvider).open(material.url)) return;
    await Clipboard.setData(ClipboardData(text: material.url));
    messenger.showSnackBar(
      const SnackBar(
        content: Text('Не удалось открыть ссылку, она скопирована'),
      ),
    );
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final text = Theme.of(context).textTheme;
    return LearningTile(
      onTap: () => _open(context, ref),
      child: Row(
        children: [
          Icon(
            material.isFile ? Icons.description_outlined : Icons.link,
            color: material.isFile ? AppColors.accentOrange : AppColors.primary,
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  material.title,
                  style: text.titleSmall,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                ),
                Text(
                  material.url,
                  style: text.bodySmall,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
                if (material.author != null || material.createdAt != null)
                  Text(
                    [
                      ?material.author,
                      if (material.createdAt != null)
                        formatDayMonth(material.createdAt),
                    ].join(' · '),
                    style: text.bodySmall,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
              ],
            ),
          ),
          const SizedBox(width: 8),
          FlowBadge(
            label: material.isFile ? 'Файл' : 'Ссылка',
            tone: material.isFile ? FlowTone.orange : FlowTone.violet,
          ),
        ],
      ),
    );
  }
}
