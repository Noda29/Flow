import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/router/app_routes.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../data/models/dashboard.dart';

/// Labels of `EventCard.subtype` that are not lesson types
/// (web `EVENT_SUBTYPE_LABELS`).
const Map<String, String> _eventSubtypeLabels = {
  'PERSONAL': 'Личная задача',
  'TEACHER': 'От преподавателя',
  'GROUP': 'Групповая задача',
  'COLLEGE': 'Событие колледжа',
};

String _time(DateTime? d) => d == null ? '' : DateFormat.Hm('ru').format(d);

String _dayMonth(DateTime? d) =>
    d == null ? '' : DateFormat('d MMM', 'ru').format(d);

/// «задача / задачи / задач» for [n].
String pluralTasks(int n) {
  final mod10 = n % 10;
  final mod100 = n % 100;
  if (mod10 == 1 && mod100 != 11) return 'задача';
  if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) {
    return 'задачи';
  }
  return 'задач';
}

/// Genitive form after «из»: «из 1 задачи», «из 4 задач».
String pluralTasksOf(int n) =>
    n % 10 == 1 && n % 100 != 11 ? 'задачи' : 'задач';

/// «Все задачи ›» in a card header.
class MoreLink extends StatelessWidget {
  const MoreLink({super.key, required this.label, required this.route});

  final String label;
  final String route;

  @override
  Widget build(BuildContext context) => TextButton(
    onPressed: () => context.go(route),
    style: TextButton.styleFrom(
      padding: const EdgeInsets.symmetric(horizontal: 8),
      minimumSize: const Size(0, 32),
      tapTargetSize: MaterialTapTargetSize.shrinkWrap,
    ),
    child: Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Text(label, style: Theme.of(context).textTheme.labelMedium),
        const Icon(Icons.chevron_right, size: 18),
      ],
    ),
  );
}

/// Greeting with the slogan of the mock-up and two quick buttons.
class HeroCard extends StatelessWidget {
  const HeroCard({
    super.key,
    required this.firstName,
    required this.showLearning,
  });

  final String firstName;

  /// «Начать учиться» leads to «Обучение», closed to some roles.
  final bool showLearning;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return FlowCard(
      padding: const EdgeInsets.all(20),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            firstName.isEmpty ? 'Привет!' : 'Привет, $firstName!',
            style: text.titleMedium?.copyWith(color: AppColors.mutedForeground),
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
          ),
          const SizedBox(height: 8),
          Text.rich(
            const TextSpan(
              children: [
                TextSpan(text: 'СОЗДАВАЙ\n'),
                TextSpan(
                  text: 'УЧИСЬ ',
                  style: TextStyle(color: AppColors.primary),
                ),
                TextSpan(text: 'РАЗВИВАЙСЯ'),
              ],
            ),
            style: text.headlineSmall?.copyWith(
              fontWeight: FontWeight.w800,
              height: 1.1,
            ),
          ),
          const SizedBox(height: 8),
          Text(
            'Твоё пространство для идей, знаний и проектов. '
            'Двигайся вперёд вместе с Flow!',
            style: text.bodySmall,
          ),
          const SizedBox(height: 16),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              if (showLearning)
                FlowButton(
                  label: 'Начать учиться',
                  trailingIcon: Icons.arrow_forward,
                  size: FlowButtonSize.sm,
                  onPressed: () => context.go(AppRoutes.learning),
                ),
              FlowButton(
                label: 'Мои задачи',
                variant: FlowButtonVariant.outline,
                size: FlowButtonSize.sm,
                onPressed: () => context.go(AppRoutes.tasks),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

/// A row inside a card: white rounded tile.
class _Tile extends StatelessWidget {
  const _Tile({required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) => DecoratedBox(
    decoration: const BoxDecoration(
      color: AppColors.surface,
      borderRadius: AppRadii.controlRadius,
    ),
    child: Padding(padding: const EdgeInsets.all(12), child: child),
  );
}

/// Column of tiles with 8 px gaps.
class _TileList extends StatelessWidget {
  const _TileList({required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      for (var i = 0; i < children.length; i++) ...[
        if (i > 0) const SizedBox(height: 8),
        children[i],
      ],
    ],
  );
}

/// Empty state inside a card. Not [EmptyView]: that one centers itself in a
/// scroll view, which needs a bounded height, and a card in a list has none.
class _CardEmpty extends StatelessWidget {
  const _CardEmpty({required this.title, this.message, required this.icon});

  final String title;
  final String? message;
  final IconData icon;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 12),
      child: Column(
        children: [
          DecoratedBox(
            decoration: const BoxDecoration(
              color: AppColors.primarySoft,
              shape: BoxShape.circle,
            ),
            child: Padding(
              padding: const EdgeInsets.all(12),
              child: Icon(icon, color: AppColors.primary, size: 24),
            ),
          ),
          const SizedBox(height: 8),
          Text(title, style: text.titleSmall, textAlign: TextAlign.center),
          if (message != null) ...[
            const SizedBox(height: 4),
            Text(message!, style: text.bodySmall, textAlign: TextAlign.center),
          ],
        ],
      ),
    );
  }
}

/// «Расписание на сегодня».
class ScheduleCard extends StatelessWidget {
  const ScheduleCard({super.key, required this.lessons, this.showMore = true});

  final List<DashboardLesson> lessons;

  /// «Всё расписание ›» leads to «Обучение», closed to some roles.
  final bool showMore;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return FlowCard(
      title: 'Расписание на сегодня',
      trailing: showMore
          ? const MoreLink(label: 'Всё', route: AppRoutes.learning)
          : null,
      child: lessons.isEmpty
          ? const _CardEmpty(
              title: 'Сегодня занятий нет',
              message: 'Можно отдохнуть 🎉',
              icon: Icons.event_available_outlined,
            )
          : _TileList(
              children: [
                for (final l in lessons)
                  _Tile(
                    child: Row(
                      children: [
                        _LessonIcon(type: l.type),
                        const SizedBox(width: 12),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                '${_time(l.startsAt)} – ${_time(l.endsAt)}',
                                style: text.bodySmall,
                              ),
                              Text(
                                l.subjectName,
                                style: text.titleSmall,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                              Text(
                                [
                                  EntityStyles.lessonTypeOf(l.type).label,
                                  if (l.roomCode != null)
                                    'Аудитория ${l.roomCode}',
                                ].join(' · '),
                                style: text.bodySmall,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
                  ),
              ],
            ),
    );
  }
}

class _LessonIcon extends StatelessWidget {
  const _LessonIcon({required this.type});

  final String type;

  @override
  Widget build(BuildContext context) {
    final style = EntityStyles.lessonTypeOf(type);
    return DecoratedBox(
      decoration: BoxDecoration(
        color: style.color,
        borderRadius: AppRadii.controlRadius,
      ),
      child: const Padding(
        padding: EdgeInsets.all(10),
        child: Icon(
          Icons.menu_book_outlined,
          size: 20,
          color: AppColors.primaryForeground,
        ),
      ),
    );
  }
}

/// «Мои задачи» of a student.
class MyTasksCard extends StatelessWidget {
  const MyTasksCard({super.key, required this.tasks});

  final List<DashboardTask> tasks;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return FlowCard(
      title: 'Мои задачи',
      trailing: const MoreLink(label: 'Все', route: AppRoutes.tasks),
      child: tasks.isEmpty
          ? const _CardEmpty(
              title: 'Задач нет',
              message: 'Новые задачи появятся здесь.',
              icon: Icons.checklist_outlined,
            )
          : _TileList(
              children: [
                for (final t in tasks)
                  _Tile(
                    child: Row(
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                t.title,
                                style: text.titleSmall,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                              Text(
                                t.author != null
                                    ? 'От: ${t.author}'
                                    : (t.subjectName ?? 'Личная задача'),
                                style: text.bodySmall,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                              if (t.deadline != null) ...[
                                const SizedBox(height: 4),
                                FlowBadge(
                                  label: 'Срок: ${_dayMonth(t.deadline)}',
                                  tone: EntityStyles.deadlineTone(t.deadline),
                                ),
                              ],
                            ],
                          ),
                        ),
                        const SizedBox(width: 8),
                        FlowBadge.taskStatus(t.status),
                      ],
                    ),
                  ),
              ],
            ),
    );
  }
}

/// «Задачи группам» of a teacher: how many of the assigned are done.
class AuthoredTasksCard extends StatelessWidget {
  const AuthoredTasksCard({super.key, required this.tasks});

  final List<DashboardAuthoredTask> tasks;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return FlowCard(
      title: 'Задачи группам',
      trailing: const MoreLink(label: 'Все', route: AppRoutes.tasks),
      child: tasks.isEmpty
          ? const _CardEmpty(
              title: 'Задач нет',
              message: 'Задачи, которые вы выдадите группам, появятся здесь.',
              icon: Icons.checklist_outlined,
            )
          : _TileList(
              children: [
                for (final t in tasks)
                  _Tile(
                    child: Row(
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                t.title,
                                style: text.titleSmall,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                              Text(
                                [
                                  ?t.subjectName,
                                  if (t.deadline != null)
                                    'срок ${_dayMonth(t.deadline)}',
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
                          label: '${t.safeDone} из ${t.assigned}',
                          tone: t.assigned > 0 && t.safeDone == t.assigned
                              ? FlowTone.green
                              : FlowTone.violet,
                        ),
                      ],
                    ),
                  ),
              ],
            ),
    );
  }
}

/// «Сообщество»: chats with their last message.
class ChatsCard extends StatelessWidget {
  const ChatsCard({super.key, required this.chats});

  final List<DashboardChat> chats;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return FlowCard(
      title: 'Сообщество',
      trailing: const MoreLink(label: 'Все чаты', route: AppRoutes.community),
      child: chats.isEmpty
          ? const _CardEmpty(
              title: 'Чатов пока нет',
              icon: Icons.forum_outlined,
            )
          : _TileList(
              children: [
                for (final c in chats)
                  _Tile(
                    child: Row(
                      children: [
                        const DecoratedBox(
                          decoration: BoxDecoration(
                            color: AppColors.primarySoft,
                            borderRadius: AppRadii.controlRadius,
                          ),
                          child: Padding(
                            padding: EdgeInsets.all(10),
                            child: Icon(
                              Icons.forum_outlined,
                              size: 20,
                              color: AppColors.primary,
                            ),
                          ),
                        ),
                        const SizedBox(width: 12),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                c.title,
                                style: text.titleSmall,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                              Text(
                                c.lastMessage ?? 'Сообщений пока нет',
                                style: text.bodySmall,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
                  ),
              ],
            ),
    );
  }
}

/// «Ближайшие события»: lessons, deadlines and college events.
class EventsCard extends StatelessWidget {
  const EventsCard({super.key, required this.events});

  final List<DashboardEvent> events;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return FlowCard(
      title: 'Ближайшие события',
      trailing: const MoreLink(label: 'Календарь', route: AppRoutes.calendar),
      child: events.isEmpty
          ? const _CardEmpty(
              title: 'Событий нет',
              message:
                  'Ближайшие пары, дедлайны и события кампуса появятся здесь.',
              icon: Icons.event_outlined,
            )
          : _TileList(
              children: [
                for (final e in events)
                  _Tile(
                    child: Row(
                      children: [
                        SizedBox(
                          width: 44,
                          child: Column(
                            children: [
                              Text(
                                e.startsAt == null ? '—' : '${e.startsAt!.day}',
                                style: text.titleMedium,
                              ),
                              Text(
                                e.startsAt == null
                                    ? ''
                                    : DateFormat(
                                        'MMM',
                                        'ru',
                                      ).format(e.startsAt!),
                                style: text.bodySmall,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                            ],
                          ),
                        ),
                        const SizedBox(width: 8),
                        DecoratedBox(
                          decoration: BoxDecoration(
                            color: EntityStyles.calendarItemTone(
                              e.itemType,
                              e.subtype,
                            ).foreground,
                            shape: BoxShape.circle,
                          ),
                          child: const SizedBox.square(dimension: 8),
                        ),
                        const SizedBox(width: 12),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                e.title,
                                style: text.titleSmall,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                              if (e.subtype != null)
                                Text(
                                  _eventSubtypeLabels[e.subtype] ??
                                      EntityStyles.lessonTypeOf(e.subtype)
                                          .label,
                                  style: text.bodySmall,
                                  maxLines: 1,
                                  overflow: TextOverflow.ellipsis,
                                ),
                            ],
                          ),
                        ),
                      ],
                    ),
                  ),
              ],
            ),
    );
  }
}

/// «Мой прогресс»: tasks done this month.
class ProgressCard extends StatelessWidget {
  const ProgressCard({super.key, required this.progress, this.showMore = true});

  final DashboardProgress? progress;

  /// «Подробнее ›» leads to «Прогресс» (students only).
  final bool showMore;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final p = progress;
    return FlowCard(
      title: 'Мой прогресс',
      trailing: showMore
          ? const MoreLink(label: 'Подробнее', route: AppRoutes.progress)
          : null,
      child: p == null
          ? const _CardEmpty(
              title: 'Данных о прогрессе пока нет',
              icon: Icons.emoji_events_outlined,
            )
          : Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  '${p.percent}%',
                  style: text.headlineSmall?.copyWith(
                    color: AppColors.primary,
                    fontWeight: FontWeight.w800,
                  ),
                ),
                const SizedBox(height: 8),
                ClipRRect(
                  borderRadius: AppRadii.controlRadius,
                  child: LinearProgressIndicator(
                    value: p.percent / 100,
                    minHeight: 8,
                    color: AppColors.primary,
                    backgroundColor: AppColors.primarySoft,
                  ),
                ),
                const SizedBox(height: 8),
                Text(
                  '${p.safeDone} из ${p.safeTotal} '
                  '${pluralTasksOf(p.safeTotal)} выполнено в этом месяце',
                  style: text.bodySmall,
                ),
              ],
            ),
    );
  }
}

/// Violet banner «Твой помощник Флоу» with the count of high-risk tasks.
class AssistantBanner extends StatelessWidget {
  const AssistantBanner({super.key, required this.highRisk});

  final int highRisk;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    const onPrimary = AppColors.primaryForeground;
    return DecoratedBox(
      decoration: const BoxDecoration(
        borderRadius: AppRadii.cardRadius,
        boxShadow: AppShadows.card,
        gradient: LinearGradient(
          colors: [AppColors.primary, AppColors.primaryGradientEnd],
        ),
      ),
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                const Icon(Icons.auto_awesome, color: onPrimary),
                const SizedBox(width: 8),
                Expanded(
                  child: Text(
                    'Твой помощник Флоу',
                    style: text.titleMedium?.copyWith(color: onPrimary),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 8),
            if (highRisk > 0)
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Icon(
                    Icons.warning_amber_rounded,
                    size: 18,
                    color: onPrimary,
                  ),
                  const SizedBox(width: 6),
                  Expanded(
                    child: Text(
                      '$highRisk ${pluralTasks(highRisk)} с высоким риском '
                      'не успеть к сроку',
                      style: text.bodyMedium?.copyWith(color: onPrimary),
                    ),
                  ),
                ],
              )
            else
              Text(
                'Подобрать материалы · Составить план · Найти идеи',
                style: text.bodyMedium?.copyWith(color: onPrimary),
              ),
            const SizedBox(height: 16),
            FlowButton(
              label: 'Начать чат',
              trailingIcon: Icons.arrow_forward,
              variant: FlowButtonVariant.outline,
              size: FlowButtonSize.sm,
              onPressed: () => context.go(AppRoutes.assistant),
            ),
          ],
        ),
      ),
    );
  }
}

/// Skeleton in the shape of the screen while `/api/dashboard` loads.
class DashboardSkeleton extends StatelessWidget {
  const DashboardSkeleton({super.key});

  @override
  Widget build(BuildContext context) => Semantics(
    label: 'Загрузка',
    child: ListView(
      physics: const NeverScrollableScrollPhysics(),
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
      children: const [
        Skeleton(height: 200, radius: AppRadii.cardRadius),
        SizedBox(height: 16),
        Skeleton(height: 220, radius: AppRadii.cardRadius),
        SizedBox(height: 16),
        Skeleton(height: 180, radius: AppRadii.cardRadius),
      ],
    ),
  );
}
