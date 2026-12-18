import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/auth/auth_notifier.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/learning_providers.dart';
import '../../data/learning_api.dart';
import '../../data/models/attendance_models.dart';
import '../../data/models/learning_models.dart';
import '../widgets/learning_widgets.dart';

/// Labels and tones of attendance statuses (web `ATTENDANCE_STATUS`).
/// A lookup table, not a `switch`: core `EntityStyles` has no attendance yet.
const Map<String, ({String label, FlowTone tone})> attendanceStatusStyles = {
  'PRESENT': (label: 'Присутствовал', tone: FlowTone.green),
  'LATE': (label: 'Опоздал', tone: FlowTone.orange),
  'EXCUSED': (label: 'Уважительная', tone: FlowTone.violet),
  'ABSENT': (label: 'Отсутствовал', tone: FlowTone.red),
};

/// Percentage colour: ≥ 80 green, 60–79 orange, < 60 red, unknown gray.
FlowTone attendanceTone(int? percent) {
  if (percent == null) return FlowTone.gray;
  if (percent >= 80) return FlowTone.green;
  if (percent >= 60) return FlowTone.orange;
  return FlowTone.red;
}

String formatPercent(int? percent) => percent == null ? '—' : '$percent%';

FlowBadge _statusBadge(String? status) {
  final style = attendanceStatusStyles[status];
  return style == null
      ? const FlowBadge(label: 'Не отмечен', tone: FlowTone.gray)
      : FlowBadge(label: style.label, tone: style.tone);
}

/// «Посещаемость»: a student sees the own percentage per course and the
/// lesson history; a teacher marks the group of a lesson of their course;
/// a curator reads the courses of the group.
class AttendanceTab extends StatelessWidget {
  const AttendanceTab({super.key, required this.isStudent});

  final bool isStudent;

  /// The horizontal row of course chips that filters the student's history.
  static const Key historyFilter = ValueKey('attendance-history-filter');

  @override
  Widget build(BuildContext context) =>
      isStudent ? const _MyAttendanceView() : const _GroupAttendanceView();
}

// --- student ---------------------------------------------------------------

class _MyAttendanceView extends ConsumerStatefulWidget {
  const _MyAttendanceView();

  @override
  ConsumerState<_MyAttendanceView> createState() => _MyAttendanceViewState();
}

class _MyAttendanceViewState extends ConsumerState<_MyAttendanceView> {
  /// History filter; null = every course.
  int? _courseId;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return AsyncStateView<MyAttendance>(
      value: ref.watch(myAttendanceProvider),
      isEmpty: (my) => my.courses.isEmpty,
      emptyTitle: 'Курсов пока нет',
      emptyIcon: Icons.event_available_outlined,
      onRetry: () => ref.invalidate(myAttendanceProvider),
      data: (my) {
        final history = _courseId == null
            ? my.history
            : my.history.where((h) => h.courseId == _courseId).toList();
        final marked = my.courses.where((c) => c.summary.total > 0).toList();
        return ListView(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 24),
          children: [
            _OverallCard(summary: my.overall),
            const SizedBox(height: 16),
            Text('По курсам', style: text.titleMedium),
            const SizedBox(height: 8),
            for (final c in my.courses) ...[
              _CourseRow(course: c),
              const SizedBox(height: 8),
            ],
            const SizedBox(height: 8),
            Text('История занятий', style: text.titleMedium),
            if (marked.isNotEmpty)
              SizedBox(
                key: AttendanceTab.historyFilter,
                height: 56,
                child: ListView(
                  scrollDirection: Axis.horizontal,
                  padding: const EdgeInsets.symmetric(vertical: 8),
                  children: [
                    ChoiceChip(
                      label: const Text('Все'),
                      selected: _courseId == null,
                      onSelected: (_) => setState(() => _courseId = null),
                    ),
                    for (final c in marked) ...[
                      const SizedBox(width: 8),
                      ChoiceChip(
                        label: Text(c.subjectName),
                        selected: _courseId == c.courseId,
                        onSelected: (_) =>
                            setState(() => _courseId = c.courseId),
                      ),
                    ],
                  ],
                ),
              ),
            const SizedBox(height: 4),
            if (history.isEmpty)
              Text('Отметок пока нет', style: text.bodySmall)
            else
              for (final h in history) ...[
                _HistoryRow(entry: h),
                const SizedBox(height: 8),
              ],
          ],
        );
      },
    );
  }
}

class _OverallCard extends StatelessWidget {
  const _OverallCard({required this.summary});

  final AttendanceSummary summary;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final tone = attendanceTone(summary.percent);
    return LearningTile(
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('Общая посещаемость', style: text.titleSmall),
                const SizedBox(height: 4),
                Text(
                  'Отмечено занятий: ${summary.total}',
                  style: text.bodySmall,
                ),
                Text(
                  'Опозданий: ${summary.late} · уважительных: '
                  '${summary.excused} · пропусков: ${summary.absent}',
                  style: text.bodySmall,
                ),
              ],
            ),
          ),
          const SizedBox(width: 8),
          Text(
            formatPercent(summary.percent),
            style: text.headlineSmall?.copyWith(color: tone.foreground),
          ),
        ],
      ),
    );
  }
}

class _CourseRow extends StatelessWidget {
  const _CourseRow({required this.course});

  final CourseAttendanceSummary course;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final s = course.summary;
    return LearningTile(
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  course.subjectName,
                  style: text.titleSmall,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                ),
                Text(
                  s.total == 0
                      ? 'Отметок пока нет'
                      : 'Занятий: ${s.total} · пропусков: ${s.absent}',
                  style: text.bodySmall,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ],
            ),
          ),
          const SizedBox(width: 8),
          FlowBadge(
            label: formatPercent(s.percent),
            tone: attendanceTone(s.percent),
          ),
        ],
      ),
    );
  }
}

class _HistoryRow extends StatelessWidget {
  const _HistoryRow({required this.entry});

  final AttendanceHistoryEntry entry;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final type = EntityStyles.lessonTypeOf(entry.type).label;
    return LearningTile(
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  '${formatDayMonth(entry.startsAt)}, '
                  '${formatTime(entry.startsAt)} · $type',
                  style: text.bodySmall,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
                Text(
                  entry.subjectName,
                  style: text.titleSmall,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                ),
                if (entry.note != null)
                  Text(
                    entry.note!,
                    style: text.bodySmall,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                  ),
              ],
            ),
          ),
          const SizedBox(width: 8),
          _statusBadge(entry.status),
        ],
      ),
    );
  }
}

// --- teacher and curator ---------------------------------------------------

class _GroupAttendanceView extends ConsumerStatefulWidget {
  const _GroupAttendanceView();

  @override
  ConsumerState<_GroupAttendanceView> createState() =>
      _GroupAttendanceViewState();
}

class _GroupAttendanceViewState extends ConsumerState<_GroupAttendanceView> {
  int? _courseId;

  @override
  Widget build(BuildContext context) {
    final userId = ref.watch(authProvider).user?.id;
    return AsyncStateView<List<Course>>(
      value: ref.watch(myCoursesProvider),
      isEmpty: (list) => list.isEmpty,
      emptyTitle: 'Курсов пока нет',
      emptyIcon: Icons.event_available_outlined,
      onRetry: () => ref.invalidate(myCoursesProvider),
      data: (courses) {
        final selected = courses.firstWhere(
          (c) => c.id == _courseId,
          orElse: () => courses.first,
        );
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
                    onSelected: (_) => setState(() => _courseId = c.id),
                  );
                },
              ),
            ),
            Expanded(
              child: _CourseAttendanceView(
                key: ValueKey(selected.id),
                courseId: selected.id,
                // Only the teacher of the course marks; a curator reads.
                canMark: userId != null && selected.teacherId == userId,
              ),
            ),
          ],
        );
      },
    );
  }
}

class _CourseAttendanceView extends ConsumerStatefulWidget {
  const _CourseAttendanceView({
    super.key,
    required this.courseId,
    required this.canMark,
  });

  final int courseId;
  final bool canMark;

  @override
  ConsumerState<_CourseAttendanceView> createState() =>
      _CourseAttendanceViewState();
}

class _CourseAttendanceViewState extends ConsumerState<_CourseAttendanceView> {
  int? _lessonId;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return AsyncStateView<CourseAttendance>(
      value: ref.watch(courseAttendanceProvider(widget.courseId)),
      isEmpty: (c) => c.lessons.isEmpty,
      emptyTitle: 'Занятий ещё не было',
      emptyMessage: 'Посещаемость отмечается после начала занятия.',
      emptyIcon: Icons.event_available_outlined,
      onRetry: () => ref.invalidate(courseAttendanceProvider(widget.courseId)),
      data: (course) {
        final lesson = course.lessons.firstWhere(
          (l) => l.lessonId == _lessonId,
          orElse: () => course.lessons.first,
        );
        return ListView(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
          children: [
            Text('Занятие', style: text.titleMedium),
            SizedBox(
              height: 56,
              child: ListView.separated(
                scrollDirection: Axis.horizontal,
                padding: const EdgeInsets.symmetric(vertical: 8),
                itemCount: course.lessons.length,
                separatorBuilder: (_, _) => const SizedBox(width: 8),
                itemBuilder: (_, i) {
                  final l = course.lessons[i];
                  return ChoiceChip(
                    label: Text(
                      '${formatDayMonth(l.startsAt)} · '
                      '${EntityStyles.lessonTypeOf(l.type).label}',
                    ),
                    selected: l.lessonId == lesson.lessonId,
                    onSelected: (_) => setState(() => _lessonId = l.lessonId),
                  );
                },
              ),
            ),
            LessonSheet(
              key: ValueKey(lesson.lessonId),
              courseId: widget.courseId,
              lessonId: lesson.lessonId,
              canMark: widget.canMark,
            ),
            const SizedBox(height: 16),
            Text('Итоги по студентам', style: text.titleMedium),
            const SizedBox(height: 8),
            for (final s in course.students) ...[
              LearningTile(
                child: Row(
                  children: [
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            s.fullName,
                            style: text.bodyMedium,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                          ),
                          Text(
                            'Пропусков: ${s.summary.absent} · '
                            'опозданий: ${s.summary.late}',
                            style: text.bodySmall,
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(width: 8),
                    FlowBadge(
                      label: formatPercent(s.summary.percent),
                      tone: attendanceTone(s.summary.percent),
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 8),
            ],
          ],
        );
      },
    );
  }
}

/// The group of one lesson. The teacher of the course switches statuses
/// locally and saves them with one PUT; others only read.
class LessonSheet extends ConsumerStatefulWidget {
  const LessonSheet({
    super.key,
    required this.courseId,
    required this.lessonId,
    required this.canMark,
  });

  final int courseId;
  final int lessonId;
  final bool canMark;

  static const Key saveButton = ValueKey('attendance-save');
  static const Key allPresentButton = ValueKey('attendance-all-present');

  @override
  ConsumerState<LessonSheet> createState() => _LessonSheetState();
}

class _LessonSheetState extends ConsumerState<LessonSheet> {
  /// Unsaved changes: studentId → status.
  final Map<int, String> _draft = {};
  bool _saving = false;
  String? _error;

  Future<void> _save(List<StudentMark> students) async {
    setState(() {
      _saving = true;
      _error = null;
    });
    final marks = [
      for (final s in students)
        if ((_draft[s.studentId] ?? s.status) != null)
          AttendanceMark(
            studentId: s.studentId,
            status: _draft[s.studentId] ?? s.status!,
            note: s.note,
          ),
    ];
    try {
      await ref
          .read(learningApiProvider)
          .markAttendance(widget.lessonId, marks);
      if (!mounted) return;
      ref
        ..invalidate(lessonAttendanceProvider(widget.lessonId))
        ..invalidate(courseAttendanceProvider(widget.courseId));
      setState(_draft.clear);
      ScaffoldMessenger.maybeOf(
        context,
      )?.showSnackBar(const SnackBar(content: Text('Посещаемость сохранена')));
    } catch (error) {
      if (!mounted) return;
      setState(
        () => _error = ApiException.messageOf(
          error,
          fallback: 'Не удалось сохранить посещаемость',
        ),
      );
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final sheet = ref.watch(lessonAttendanceProvider(widget.lessonId));

    if (sheet.hasError && !sheet.hasValue) {
      return Column(
        children: [
          Text(
            ApiException.messageOf(
              sheet.error,
              fallback: 'Не удалось загрузить отметки',
            ),
            style: text.bodySmall?.copyWith(color: AppColors.danger),
            textAlign: TextAlign.center,
          ),
          const SizedBox(height: 8),
          FlowButton(
            label: 'Повторить',
            icon: Icons.refresh,
            variant: FlowButtonVariant.soft,
            size: FlowButtonSize.sm,
            onPressed: () =>
                ref.invalidate(lessonAttendanceProvider(widget.lessonId)),
          ),
        ],
      );
    }
    if (!sheet.hasValue) {
      return const Skeleton(height: 160, radius: AppRadii.cardRadius);
    }
    final students = sheet.requireValue.students;
    if (students.isEmpty) {
      return Text('В группе пока нет студентов', style: text.bodySmall);
    }

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        for (final s in students) ...[
          LearningTile(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        s.fullName,
                        style: text.titleSmall,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                      ),
                    ),
                    if (!widget.canMark) ...[
                      const SizedBox(width: 8),
                      _statusBadge(s.status),
                    ],
                  ],
                ),
                if (widget.canMark) ...[
                  const SizedBox(height: 6),
                  Wrap(
                    spacing: 6,
                    runSpacing: 6,
                    children: [
                      for (final status in attendanceStatuses)
                        ChoiceChip(
                          label: Text(attendanceStatusStyles[status]!.label),
                          selected: (_draft[s.studentId] ?? s.status) == status,
                          onSelected: _saving
                              ? null
                              : (_) => setState(
                                  () => _draft[s.studentId] = status,
                                ),
                        ),
                    ],
                  ),
                ],
              ],
            ),
          ),
          const SizedBox(height: 8),
        ],
        if (widget.canMark) ...[
          if (_error != null)
            Padding(
              padding: const EdgeInsets.only(bottom: 8),
              child: Text(
                _error!,
                style: text.bodySmall?.copyWith(color: AppColors.danger),
              ),
            ),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            alignment: WrapAlignment.end,
            children: [
              FlowButton(
                key: LessonSheet.allPresentButton,
                label: 'Все присутствуют',
                variant: FlowButtonVariant.soft,
                size: FlowButtonSize.sm,
                onPressed: _saving
                    ? null
                    : () => setState(() {
                        for (final s in students) {
                          _draft.putIfAbsent(
                            s.studentId,
                            () => s.status ?? 'PRESENT',
                          );
                        }
                      }),
              ),
              FlowButton(
                key: LessonSheet.saveButton,
                label: 'Сохранить',
                icon: Icons.check,
                size: FlowButtonSize.sm,
                loading: _saving,
                onPressed: _draft.isEmpty || _saving
                    ? null
                    : () => _save(students),
              ),
            ],
          ),
        ],
      ],
    );
  }
}
