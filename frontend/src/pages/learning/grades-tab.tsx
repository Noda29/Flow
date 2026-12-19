import { Award } from 'lucide-react'
import { useGrades, useMyGrade } from '@/api/generated/grades/grades'
import type { CourseResponse } from '@/api/generated/model'
import { useMyCourses } from '@/api/generated/schedule/schedule'
import { useAuth } from '@/auth/use-auth'
import { EmptyState, ErrorState, QueryState, Skeleton } from '@/components/states'
import { clampPercent } from '@/lib/progress'
import { cn } from '@/lib/utils'
import { useI18n } from '@/i18n/use-i18n'

/** «Оценки»: a student sees own final grade per course, a teacher/curator sees the group list. */
export function GradesTab() {
  const { role } = useAuth()
  const courses = useMyCourses()
  const { t } = useI18n()

  return (
    <section className="flex flex-col gap-4">
      <h1 className="text-2xl font-bold">{t('grades.title')}</h1>
      <QueryState
        query={courses}
        isEmpty={(data) => data.length === 0}
        empty={<EmptyState icon={<Award className="size-6" />} title={t('grades.empty')} />}
      >
        {(list) =>
          role === 'STUDENT' ? (
            <ul className="flex flex-col gap-2">
              {list.map((c) => (
                <MyGradeRow key={c.id} course={c} />
              ))}
            </ul>
          ) : (
            <div className="flex flex-col gap-5">
              {list.map((c) => (
                <GroupGrades key={c.id} course={c} />
              ))}
            </div>
          )
        }
      </QueryState>
    </section>
  )
}

function MyGradeRow({ course }: { course: CourseResponse }) {
  const { t } = useI18n()
  const grade = useMyGrade(course.id ?? 0, { query: { enabled: course.id !== undefined } })

  return (
    <li className="flex items-center gap-4 rounded-card bg-surface p-3 shadow-sm">
      <div className="min-w-0 flex-1">
        <p className="truncate font-semibold">{course.subjectName}</p>
        <p className="text-xs text-muted-foreground">
          {grade.data ? t('grades.graded', { n: grade.data.gradedWorks ?? 0 }) : course.teacherName}
        </p>
      </div>
      {grade.isPending ? (
        <Skeleton className="h-8 w-28" />
      ) : grade.isError ? (
        <span className="text-xs text-danger">{t('grades.error')}</span>
      ) : (
        <PercentBar value={grade.data?.finalPercent} hasWorks={(grade.data?.gradedWorks ?? 0) > 0} />
      )}
    </li>
  )
}

function GroupGrades({ course }: { course: CourseResponse }) {
  const { t } = useI18n()
  const grades = useGrades(course.id ?? 0, { query: { enabled: course.id !== undefined } })

  return (
    <div>
      <h2 className="mb-2 font-semibold">
        {course.subjectName} <span className="text-sm font-normal text-muted-foreground">· {course.groupCode}</span>
      </h2>
      {grades.isPending ? (
        <Skeleton className="h-24" />
      ) : grades.isError ? (
        <ErrorState onRetry={() => grades.refetch()} className="py-4" />
      ) : (grades.data ?? []).length === 0 ? (
        <p className="text-sm text-muted-foreground">{t('grades.noStudents')}</p>
      ) : (
        <div className="overflow-x-auto rounded-card bg-surface">
          <table className="w-full text-sm">
            <thead className="text-left text-muted-foreground">
              <tr>
                <th className="px-3 py-2 font-medium">{t('grades.student')}</th>
                <th className="px-3 py-2 font-medium">{t('grades.works')}</th>
                <th className="px-3 py-2 font-medium">{t('grades.final')}</th>
              </tr>
            </thead>
            <tbody>
              {grades.data?.map((g) => (
                <tr key={g.student?.id} className="border-t border-border">
                  <td className="px-3 py-2">{g.student?.fullName}</td>
                  <td className="px-3 py-2">{g.gradedWorks ?? 0}</td>
                  <td className="px-3 py-2">
                    <PercentBar value={g.finalPercent} hasWorks={(g.gradedWorks ?? 0) > 0} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}

function PercentBar({ value, hasWorks }: { value: number | undefined; hasWorks: boolean }) {
  const { t } = useI18n()
  if (!hasWorks) return <span className="text-xs text-muted-foreground">{t('grades.noGrades')}</span>
  const p = clampPercent(value)
  const color = p >= 85 ? 'bg-success' : p >= 60 ? 'bg-primary' : 'bg-danger'
  return (
    <div className="flex items-center gap-2" aria-label={t('grades.finalAria', { p })}>
      <div className="h-2 w-20 overflow-hidden rounded-full bg-primary-soft">
        <div className={cn('h-full rounded-full', color)} style={{ width: `${p}%` }} />
      </div>
      <span className="w-10 text-right font-semibold">{p}%</span>
    </div>
  )
}
