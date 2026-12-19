import { PolarAngleAxis, RadialBar, RadialBarChart, ResponsiveContainer } from 'recharts'
import { progressSummary } from '@/lib/progress'
import { useI18n } from '@/i18n/use-i18n'

type ProgressRingProps = {
  done?: number
  total?: number
  /** Text under the numbers, e.g. «задач за май». */
  caption?: string
}

/** «Мой прогресс»: share of finished tasks as a ring. Numbers are sanitised (no «17 из 5»). */
export function ProgressRing({ done, total, caption }: ProgressRingProps) {
  const p = progressSummary({ done, total })
  const { t } = useI18n()

  return (
    <figure className="flex items-center gap-4" aria-label={t('progress.ring', { done: p.done, total: p.total, percent: p.percent })}>
      <div className="relative size-32 shrink-0">
        <ResponsiveContainer width="100%" height="100%">
          <RadialBarChart innerRadius="78%" outerRadius="100%" data={[{ value: p.percent }]} startAngle={90} endAngle={-270}>
            <PolarAngleAxis type="number" domain={[0, 100]} tick={false} axisLine={false} />
            <RadialBar dataKey="value" cornerRadius={12} fill="var(--color-primary)" background={{ fill: 'var(--color-primary-soft)' }} isAnimationActive={false} />
          </RadialBarChart>
        </ResponsiveContainer>
        <span className="absolute inset-0 grid place-items-center text-2xl font-extrabold">{p.percent}%</span>
      </div>
      <figcaption>
        <p className="text-lg font-bold">
          {t('progress.doneOf', { done: p.done, total: p.total })}
        </p>
        {caption && <p className="text-sm text-muted-foreground">{caption}</p>}
      </figcaption>
    </figure>
  )
}
