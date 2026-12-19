import { useMyGpa } from '@/api/generated/grades/grades'
import type { CourseGpaResponse } from '@/api/generated/model'
import { EmptyState, QueryState, Skeleton } from '@/components/states'
import { Card, CardHeader } from '@/components/ui/card'
import { useI18n } from '@/i18n/use-i18n'

/**
 * «Средний балл (GPA)»: the backend turns each course's final percent into points on the 4.0 scale
 * (90+ → 4, 80+ → 3, 70+ → 2, 60+ → 1, below → 0) and averages the courses that have grades.
 */
export function GpaCard() {
  const gpa = useMyGpa()
  const { t } = useI18n()

  return (
    <Card>
      <CardHeader title={t('gpa.title')} />
      <QueryState
        query={gpa}
        loading={<Skeleton className="h-28" />}
        isEmpty={(g) => g.gpa == null}
        empty={<EmptyState title={t('gpa.empty')} description={t('gpa.emptyHint')} />}
      >
        {(g) => (
          <div className="flex flex-col gap-4 sm:flex-row sm:items-start">
            <p className="shrink-0" aria-label={t('gpa.aria', { gpa: formatPoints(g.gpa), max: formatPoints(g.maxPoints) })}>
              <span className="text-4xl font-bold text-primary">{formatPoints(g.gpa)}</span>
              <span className="text-lg text-muted-foreground"> / {formatPoints(g.maxPoints)}</span>
            </p>
            <ul className="flex min-w-0 flex-1 flex-col gap-1.5 text-sm">
              {(g.courses ?? []).map((c) => (
                <CourseRow key={c.courseId} course={c} />
              ))}
            </ul>
          </div>
        )}
      </QueryState>
    </Card>
  )
}

function CourseRow({ course }: { course: CourseGpaResponse }) {
  const { t } = useI18n()
  const graded = course.points != null
  return (
    <li className="flex items-center justify-between gap-3">
      <span className="truncate">{course.subjectName}</span>
      <span className={`shrink-0 ${graded ? 'font-semibold' : 'text-muted-foreground'}`}>
        {graded ? `${Math.round(course.finalPercent ?? 0)}% → ${formatPoints(course.points)}` : t('gpa.noGrades')}
      </span>
    </li>
  )
}

/** 3 → «3.0», 3.33 → «3.33», nothing → «—». */
function formatPoints(value: number | null | undefined): string {
  if (value == null) return '—'
  return Number.isInteger(value) ? value.toFixed(1) : String(value)
}
