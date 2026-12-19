import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { DayLoadResponse } from '@/api/generated/model'
import { formatShortWeekday } from '@/lib/format'
import { useI18n } from '@/i18n/use-i18n'

/** «Статистика недели»: how many deadlines fall on each day Пн–Вс. */
export function WeekLoadChart({ days }: { days: DayLoadResponse[] }) {
  const { t } = useI18n()
  const data = days
    .filter((d): d is Required<Pick<DayLoadResponse, 'day'>> & DayLoadResponse => Boolean(d.day))
    .map((d) => ({ label: formatShortWeekday(d.day), due: Math.max(0, d.due ?? 0) }))

  return (
    <div className="h-56 w-full" role="img" aria-label={data.map((d) => `${d.label}: ${d.due}`).join(', ')}>
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} margin={{ top: 8, right: 8, left: -24, bottom: 0 }}>
          <CartesianGrid vertical={false} stroke="var(--color-border)" />
          <XAxis dataKey="label" tickLine={false} axisLine={false} tick={{ fill: 'var(--color-muted-foreground)', fontSize: 12 }} />
          <YAxis allowDecimals={false} tickLine={false} axisLine={false} tick={{ fill: 'var(--color-muted-foreground)', fontSize: 12 }} />
          <Tooltip
            cursor={{ fill: 'var(--color-primary-soft)' }}
            formatter={(value) => [value, t('progress.chart.due')]}
            contentStyle={{ borderRadius: 12, border: '1px solid var(--color-border)' }}
          />
          <Bar dataKey="due" fill="var(--color-primary)" radius={[8, 8, 8, 8]} maxBarSize={28} />
        </BarChart>
      </ResponsiveContainer>
    </div>
  )
}
