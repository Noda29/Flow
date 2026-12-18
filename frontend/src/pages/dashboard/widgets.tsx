import { ClipboardList, MessagesSquare } from 'lucide-react'
import type { AuthoredTaskCard, ChatCard, EventCard, TaskCard } from '@/api/generated/model'
import { OverdueBadge } from '@/components/overdue-badge'
import { EmptyState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { Card, CardHeader } from '@/components/ui/card'
import { deadlineTone, EVENT_SUBTYPE_LABELS, formatDayMonth, isOverdue, TASK_STATUS } from '@/lib/format'
import { progressSummary } from '@/lib/progress'
import { MoreLink } from '@/components/more-link'

type TasksWidgetProps = { tasks?: TaskCard[]; authored?: AuthoredTaskCard[] }

/** «Мои задачи» for a student, «Задачи группам» for a teacher (same card, other data). */
export function TasksWidget({ tasks, authored }: TasksWidgetProps) {
  const isTeacher = authored !== undefined
  const empty = isTeacher ? authored.length === 0 : (tasks ?? []).length === 0

  return (
    <Card>
      <CardHeader title={isTeacher ? 'Задачи группам' : 'Мои задачи'} action={<MoreLink to="/tasks">Все задачи</MoreLink>} />
      {empty ? (
        <EmptyState icon={<ClipboardList className="size-6" />} title="Задач нет" description="Новые задачи появятся здесь." />
      ) : (
        <ul className="flex flex-col gap-2">
          {tasks?.map((t) => {
            const status = TASK_STATUS[t.status ?? ''] ?? { label: t.status ?? '', tone: 'gray' as const }
            return (
              <li key={t.taskId} className="flex items-center gap-3 rounded-card bg-surface p-3 shadow-sm">
                <div className="min-w-0 flex-1">
                  <p className="truncate font-semibold">{t.title}</p>
                  <p className="truncate text-xs text-muted-foreground">
                    {t.author ? `От: ${t.author}` : t.subjectName}
                  </p>
                  {t.deadline && (
                    <div className="mt-1 flex flex-wrap gap-1">
                      <Badge tone={deadlineTone(t.deadline)} className="px-2 py-0.5">
                        Срок: {formatDayMonth(t.deadline)}
                      </Badge>
                      {isOverdue(t.deadline, t.status) && <OverdueBadge className="px-2 py-0.5" />}
                    </div>
                  )}
                </div>
                <Badge tone={status.tone} className="shrink-0">
                  {status.label}
                </Badge>
              </li>
            )
          })}
          {authored?.map((t) => {
            const p = progressSummary({ done: t.done, total: t.assigned })
            return (
              <li key={t.taskId} className="flex items-center gap-3 rounded-card bg-surface p-3 shadow-sm">
                <div className="min-w-0 flex-1">
                  <p className="truncate font-semibold">{t.title}</p>
                  <p className="truncate text-xs text-muted-foreground">
                    {t.subjectName} · срок {formatDayMonth(t.deadline)}
                  </p>
                </div>
                <Badge tone={p.percent === 100 ? 'green' : 'violet'} className="shrink-0">
                  {p.done} из {p.total}
                </Badge>
              </li>
            )
          })}
        </ul>
      )}
    </Card>
  )
}

export function ChatsWidget({ chats }: { chats: ChatCard[] }) {
  return (
    <Card>
      <CardHeader title="Сообщество" action={<MoreLink to="/community">Все группы</MoreLink>} />
      {chats.length === 0 ? (
        <EmptyState icon={<MessagesSquare className="size-6" />} title="Чатов пока нет" />
      ) : (
        <ul className="flex flex-col gap-2">
          {chats.map((c) => (
            <li key={c.chatId} className="flex items-center gap-3 rounded-card bg-surface p-3 shadow-sm">
              <span className="grid size-11 shrink-0 place-items-center rounded-control bg-primary-soft text-primary">
                <MessagesSquare className="size-5" aria-hidden />
              </span>
              <div className="min-w-0 flex-1">
                <p className="truncate font-semibold">{c.title}</p>
                <p className="truncate text-sm text-muted-foreground">{c.lastMessage ?? 'Сообщений пока нет'}</p>
              </div>
            </li>
          ))}
        </ul>
      )}
    </Card>
  )
}

const EVENT_DOT: Record<string, string> = {
  LESSON: 'bg-primary',
  TASK_DEADLINE: 'bg-danger',
  EVENT: 'bg-accent-green',
}

export function EventsWidget({ events }: { events: EventCard[] }) {
  return (
    <Card>
      <CardHeader title="Ближайшие события" action={<MoreLink to="/calendar">Календарь</MoreLink>} />
      {events.length === 0 ? (
        <EmptyState title="Событий нет" description="Ближайшие пары, дедлайны и события кампуса появятся здесь." />
      ) : (
        <ul className="flex flex-col gap-2">
          {events.map((e, i) => {
            const date = e.startsAt ? new Date(e.startsAt) : undefined
            return (
              <li key={`${e.startsAt}-${i}`} className="flex items-center gap-3 rounded-card bg-surface p-3 shadow-sm">
                <div className="w-12 shrink-0 text-center leading-tight">
                  <p className="text-xl font-bold">{date?.getDate()}</p>
                  <p className="text-xs text-muted-foreground">
                    {date?.toLocaleDateString('ru-RU', { month: 'short' })}
                  </p>
                </div>
                <span className={`size-2 shrink-0 rounded-full ${EVENT_DOT[e.itemType ?? ''] ?? 'bg-accent-blue'}`} aria-hidden />
                <div className="min-w-0">
                  <p className="truncate font-semibold">{e.title}</p>
                  {e.subtype && (
                    <p className="truncate text-xs text-muted-foreground">{EVENT_SUBTYPE_LABELS[e.subtype] ?? e.subtype}</p>
                  )}
                </div>
              </li>
            )
          })}
        </ul>
      )}
    </Card>
  )
}
