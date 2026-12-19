import { TrendingDown, TrendingUp } from 'lucide-react'
import { useCourses, useMonth, useTrend, useWeek } from '@/api/generated/progress/progress'
import { ProgressRing } from '@/components/charts/progress-ring'
import { TrendChart } from '@/components/charts/trend-chart'
import { WeekLoadChart } from '@/components/charts/week-load-chart'
import { EmptyState, QueryState, Skeleton } from '@/components/states'
import { Card, CardHeader } from '@/components/ui/card'
import { clampPercent, progressSummary } from '@/lib/progress'
import { GpaCard } from './gpa-card'

/**
 * «Прогресс» (Data Analytics). Each card shows one analytics query of the backend
 * (native SQL with CTE / window functions in analytics/infra).
 * Mockup bugs fixed here: every card appears once (no duplicates) and done never exceeds total.
 */
export function ProgressPage() {
  const month = useMonth()
  const week = useWeek()
  const trend = useTrend({ weeks: 8 })
  const courses = useCourses()

  return (
    <div className="flex flex-col gap-5">
      <h1 className="text-2xl font-bold">Прогресс</h1>

      <div className="grid grid-cols-1 gap-5 lg:grid-cols-[minmax(0,22rem)_minmax(0,1fr)] [&>*]:min-w-0">
        <Card>
          <CardHeader title="Мой прогресс" />
          <QueryState query={month} loading={<Skeleton className="h-32" />}>
            {(m) => <ProgressRing done={m.done} total={m.total} caption={`задач выполнено за ${monthName(m.month)}`} />}
          </QueryState>
        </Card>

        <Card>
          <CardHeader
            title="Статистика недели"
            action={week.data && <span className="text-sm text-muted-foreground">дедлайнов: {Math.max(0, week.data.total ?? 0)}</span>}
          />
          <QueryState query={week} loading={<Skeleton className="h-56" />}>
            {(w) => <WeekLoadChart days={w.days ?? []} />}
          </QueryState>
        </Card>
      </div>

      <GpaCard />

      <Card>
        <CardHeader title="Сдано вовремя по неделям" action={<TrendBadge change={trend.data?.at(-1)?.changeFromPrevious} />} />
        <QueryState
          query={trend}
          loading={<Skeleton className="h-60" />}
          isEmpty={(t) => t.length === 0}
          empty={<EmptyState title="Пока нет данных за прошлые недели" />}
        >
          {(t) => <TrendChart weeks={t} />}
        </QueryState>
      </Card>

      <Card>
        <CardHeader title="Успеваемость по предметам" />
        <QueryState
          query={courses}
          isEmpty={(c) => c.length === 0}
          empty={<EmptyState title="Предметов пока нет" />}
        >
          {(list) => (
            <ul className="grid gap-3 md:grid-cols-2">
              {list.map((c) => {
                const tasks = progressSummary({ done: c.done, total: c.total })
                const mine = clampPercent(c.myScorePercent)
                const group = clampPercent(c.groupScorePercent)
                return (
                  <li key={c.courseId} className="flex flex-col gap-2 rounded-card bg-surface p-4 shadow-sm">
                    <div className="flex items-center justify-between gap-2">
                      <p className="font-semibold">{c.subjectName}</p>
                      <span className="text-sm text-muted-foreground">
                        задач {tasks.done} из {tasks.total}
                      </span>
                    </div>
                    <Bar label="Мой балл" value={mine} className="bg-primary" />
                    <Bar label="Средний по группе" value={group} className="bg-accent-blue" />
                  </li>
                )
              })}
            </ul>
          )}
        </QueryState>
      </Card>
    </div>
  )
}

function Bar({ label, value, className }: { label: string; value: number; className: string }) {
  return (
    <div className="flex items-center gap-3 text-sm">
      <span className="w-36 shrink-0 text-muted-foreground">{label}</span>
      <div className="h-2 flex-1 overflow-hidden rounded-full bg-primary-soft">
        <div className={`h-full rounded-full ${className}`} style={{ width: `${value}%` }} />
      </div>
      <span className="w-10 text-right font-semibold">{value}%</span>
    </div>
  )
}

function TrendBadge({ change }: { change: number | undefined }) {
  if (change === undefined || change === 0) return null
  const up = change > 0
  const Icon = up ? TrendingUp : TrendingDown
  return (
    <span className={`inline-flex items-center gap-1 text-sm font-medium ${up ? 'text-success' : 'text-danger'}`}>
      <Icon className="size-4" aria-hidden />
      {up ? '+' : ''}
      {change} к прошлой неделе
    </span>
  )
}

/** "2026-12" → «декабрь» (prepositional-free form is fine after «за»). */
function monthName(month: string | undefined): string {
  if (!month) return 'месяц'
  const [y, m] = month.split('-').map(Number)
  if (!y || !m) return 'месяц'
  return new Date(y, m - 1, 1).toLocaleDateString('ru-RU', { month: 'long' })
}
