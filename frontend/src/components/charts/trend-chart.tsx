import { Area, AreaChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { WeekTrendResponse } from '@/api/generated/model'
import { formatDayMonth } from '@/lib/format'
import { useI18n } from '@/i18n/use-i18n'

/** Deadlines per week vs. how many of them were done on time. */
export function TrendChart({ weeks }: { weeks: WeekTrendResponse[] }) {
  const { t } = useI18n()
  const data = weeks.map((w) => ({
    label: w.weekStart ? formatDayMonth(`${w.weekStart}T12:00:00`) : '',
    due: Math.max(0, w.due ?? 0),
    // never draw "on time" above "due" (same «17 из 5» protection as the ring)
    onTime: Math.min(Math.max(0, w.onTime ?? 0), Math.max(0, w.due ?? 0)),
  }))

  return (
    <div className="h-60 w-full">
      <ResponsiveContainer width="100%" height="100%">
        <AreaChart data={data} margin={{ top: 8, right: 8, left: -24, bottom: 0 }}>
          <CartesianGrid vertical={false} stroke="var(--color-border)" />
          <XAxis dataKey="label" tickLine={false} axisLine={false} tick={{ fill: 'var(--color-muted-foreground)', fontSize: 12 }} />
          <YAxis allowDecimals={false} tickLine={false} axisLine={false} tick={{ fill: 'var(--color-muted-foreground)', fontSize: 12 }} />
          <Tooltip contentStyle={{ borderRadius: 12, border: '1px solid var(--color-border)' }} />
          <Legend iconType="circle" />
          <Area type="monotone" dataKey="due" name={t('progress.chart.due')} stroke="var(--color-accent-blue)" fill="var(--color-accent-blue)" fillOpacity={0.15} />
          <Area type="monotone" dataKey="onTime" name={t('progress.chart.onTime')} stroke="var(--color-primary)" fill="var(--color-primary)" fillOpacity={0.25} />
        </AreaChart>
      </ResponsiveContainer>
    </div>
  )
}
