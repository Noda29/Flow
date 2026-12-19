import { useMemo, useState } from 'react'
import { Logo } from '@/components/layout/logo'
import { academicYear, CODE_SIZE, codePattern, studentIdNumber } from '@/lib/student-id'
import { useI18n } from '@/i18n/use-i18n'

type StudentIdCardProps = {
  userId: number
  fullName: string
  groupCode?: string
  /** Injected in tests; the card is valid for the academic year of this date. */
  today?: Date
}

/**
 * Электронный студенческий билет. Shows only safe data: name, group and the public number
 * FLOW-00012. No ИИН or document numbers, unlike the college portals we audited.
 */
export function StudentIdCard({ userId, fullName, groupCode, today }: StudentIdCardProps) {
  const [now] = useState(() => today ?? new Date())
  const { t } = useI18n()
  const number = studentIdNumber(userId)
  const cells = useMemo(() => codePattern(number), [number])

  return (
    <article
      aria-label={t('studentId.title')}
      className="relative overflow-hidden rounded-card bg-gradient-to-br from-primary to-[#8b84ff] p-5 text-primary-foreground shadow-card"
    >
      <div className="flex items-start justify-between gap-3">
        <Logo compact className="[&_span]:text-primary-foreground [&_svg]:fill-primary-foreground" />
        <p className="text-right text-xs font-semibold tracking-wide uppercase opacity-90">{t('studentId.title')}</p>
      </div>

      <div className="mt-5 flex items-end justify-between gap-4">
        <dl className="min-w-0 space-y-2">
          <div>
            <dt className="text-xs opacity-80">{t('studentId.student')}</dt>
            <dd className="text-lg leading-tight font-bold break-words">{fullName || '—'}</dd>
          </div>
          <div className="flex flex-wrap gap-x-6 gap-y-2">
            <div>
              <dt className="text-xs opacity-80">{t('studentId.group')}</dt>
              <dd className="font-semibold">{groupCode ?? '—'}</dd>
            </div>
            <div>
              <dt className="text-xs opacity-80">{t('studentId.year')}</dt>
              <dd className="font-semibold">{academicYear(now)}</dd>
            </div>
          </div>
          <div>
            <dt className="text-xs opacity-80">{t('studentId.number')}</dt>
            <dd className="font-mono text-base font-semibold tracking-wider">{number}</dd>
          </div>
        </dl>

        {/* Decorative code: drawn from the number, not scannable, so hidden from screen readers. */}
        <div
          aria-hidden
          data-testid="student-id-code"
          className="grid size-24 shrink-0 gap-0 rounded-control bg-surface p-1.5 sm:size-28"
          style={{ gridTemplateColumns: `repeat(${CODE_SIZE}, 1fr)` }}
        >
          {cells.flatMap((row, r) =>
            row.map((dark, c) => <span key={`${r}-${c}`} className={dark ? 'bg-foreground' : 'bg-transparent'} />),
          )}
        </div>
      </div>
    </article>
  )
}
