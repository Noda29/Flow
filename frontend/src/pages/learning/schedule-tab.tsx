import { CalendarX2, ChevronLeft, ChevronRight } from 'lucide-react'
import { useState } from 'react'
import { useSchedule } from '@/api/generated/schedule/schedule'
import { SchedulePeriod } from '@/api/generated/model'
import { ExportIcsButton } from '@/components/export-ics-button'
import { LessonRow } from '@/components/lesson-row'
import { EmptyState, QueryState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { addDays, formatDayMonth, formatLongDate, formatWeekRange, toIsoDate } from '@/lib/format'
import { cn } from '@/lib/utils'
import { useI18n } from '@/i18n/use-i18n'

type Period = (typeof SchedulePeriod)[keyof typeof SchedulePeriod]

/** «Расписание на сегодня» with День/Неделя switch and ‹ date › navigation. */
export function ScheduleTab() {
  const { t } = useI18n()
  const [period, setPeriod] = useState<Period>(SchedulePeriod.DAY)
  const [today] = useState(() => toIsoDate(new Date()))
  const [date, setDate] = useState(() => new Date())
  const step = period === SchedulePeriod.DAY ? 1 : 7

  const query = useSchedule({ date: toIsoDate(date), period })
  const isToday = toIsoDate(date) === today

  return (
    <section className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-bold">
          {period === SchedulePeriod.WEEK ? t('schedule.week') : isToday ? t('schedule.today') : t('schedule.title')}
        </h1>

        <div role="radiogroup" aria-label={t('schedule.period')} className="flex rounded-control bg-primary-soft p-1">
          {[
            [SchedulePeriod.DAY, t('schedule.day')],
            [SchedulePeriod.WEEK, t('schedule.weekTab')],
          ].map(([value, label]) => (
            <button
              key={value}
              role="radio"
              aria-checked={period === value}
              onClick={() => setPeriod(value as Period)}
              className={cn(
                'rounded-[0.6rem] px-4 py-1.5 text-sm font-medium',
                period === value ? 'bg-primary text-primary-foreground' : 'text-foreground',
              )}
            >
              {label}
            </button>
          ))}
        </div>

        <div className="flex items-center gap-1">
          <Button variant="ghost" size="icon" aria-label={t('action.prev')} onClick={() => setDate((d) => addDays(d, -step))}>
            <ChevronLeft className="size-5" />
          </Button>
          <span className="min-w-40 text-center font-medium">
            {period === SchedulePeriod.WEEK ? formatWeekRange(date) : formatLongDate(date)}
          </span>
          <Button variant="ghost" size="icon" aria-label={t('action.next')} onClick={() => setDate((d) => addDays(d, step))}>
            <ChevronRight className="size-5" />
          </Button>
        </div>

        <ExportIcsButton />
      </div>

      <QueryState
        query={query}
        isEmpty={(data) => (data.lessons ?? []).length === 0}
        empty={
          <EmptyState
            icon={<CalendarX2 className="size-6" />}
            title={t('schedule.empty')}
            description={period === SchedulePeriod.DAY ? t('schedule.emptyDay') : t('schedule.emptyWeek')}
          />
        }
      >
        {(data) => (
          <ul className="flex flex-col gap-2">
            {[...(data.lessons ?? [])]
              .sort((a, b) => (a.startsAt ?? '').localeCompare(b.startsAt ?? ''))
              .map((l) => (
                <LessonRow
                  key={l.id}
                  {...l}
                  dateLabel={period === SchedulePeriod.WEEK ? formatDayMonth(l.startsAt) : undefined}
                />
              ))}
          </ul>
        )}
      </QueryState>
    </section>
  )
}
