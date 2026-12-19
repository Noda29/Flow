import { BookMarked, FlaskConical, GraduationCap, PenLine } from 'lucide-react'
import { Avatar } from '@/components/ui/avatar'
import { Badge } from '@/components/ui/badge'
import { formatTimeRange, LESSON_TYPE_LABELS, LESSON_TYPE_TONES } from '@/lib/format'
import { cn } from '@/lib/utils'
import { useI18n } from '@/i18n/use-i18n'

const ICONS = {
  LECTURE: { icon: BookMarked, bg: 'bg-primary' },
  PRACTICE: { icon: PenLine, bg: 'bg-accent-orange' },
  LAB_WORK: { icon: FlaskConical, bg: 'bg-accent-green' },
  EXAM: { icon: GraduationCap, bg: 'bg-danger' },
} as const

type LessonRowProps = {
  type?: string
  subjectName?: string
  startsAt?: string
  endsAt?: string
  roomCode?: string
  teacherName?: string
  /** Show the date before the time (week view). */
  dateLabel?: string
  compact?: boolean
}

/** One lesson card, as on the «Расписание» lists of dashboard.jpg and learning.jpg. */
export function LessonRow({ type = 'LECTURE', subjectName, startsAt, endsAt, roomCode, teacherName, dateLabel, compact }: LessonRowProps) {
  const { icon: Icon, bg } = ICONS[type as keyof typeof ICONS] ?? ICONS.LECTURE
  const { t } = useI18n()
  const typeLabel = LESSON_TYPE_LABELS[type] ?? type

  return (
    <li className="flex items-center gap-3 rounded-card bg-surface p-3 shadow-sm">
      <span className={cn('grid size-11 shrink-0 place-items-center rounded-control text-white', bg)}>
        <Icon className="size-5" aria-hidden />
      </span>
      <div className="min-w-0 flex-1">
        <p className="text-xs text-muted-foreground">
          {dateLabel && <span className="mr-1 font-medium text-foreground">{dateLabel},</span>}
          {formatTimeRange(startsAt, endsAt)}
        </p>
        <p className="truncate font-semibold">{subjectName}</p>
        <p className="text-xs text-muted-foreground">
          {compact && <span className="mr-2">{typeLabel}</span>}
          {roomCode && t('lesson.room', { room: roomCode })}
        </p>
      </div>
      {!compact && teacherName && (
        <div className="hidden min-w-0 items-center gap-2 md:flex md:w-56">
          <Avatar name={teacherName} className="size-8 text-sm" />
          <div className="min-w-0">
            <p className="truncate text-sm font-medium">{teacherName}</p>
            <p className="text-xs text-muted-foreground">{t('lesson.teacher')}</p>
          </div>
        </div>
      )}
      {!compact && (
        <Badge tone={LESSON_TYPE_TONES[type] ?? 'gray'} className="shrink-0">
          {typeLabel}
        </Badge>
      )}
    </li>
  )
}
