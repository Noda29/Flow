import { BookOpen } from 'lucide-react'
import { useMyCourses } from '@/api/generated/schedule/schedule'
import { EmptyState, QueryState } from '@/components/states'
import { Avatar } from '@/components/ui/avatar'
import { Badge } from '@/components/ui/badge'
import { useI18n } from '@/i18n/use-i18n'

/** «Предметы»: courses of the student's group, or the teacher's own courses. */
export function SubjectsTab() {
  const query = useMyCourses()
  const { t } = useI18n()

  return (
    <section className="flex flex-col gap-4">
      <h1 className="text-2xl font-bold">{t('subjects.title')}</h1>
      <QueryState
        query={query}
        isEmpty={(data) => data.length === 0}
        empty={<EmptyState icon={<BookOpen className="size-6" />} title={t('subjects.empty')} />}
      >
        {(courses) => (
          <ul className="grid gap-3 sm:grid-cols-2">
            {courses.map((c) => (
              <li key={c.id} className="flex flex-col gap-3 rounded-card bg-surface p-4 shadow-sm">
                <div className="flex items-start justify-between gap-2">
                  <p className="font-semibold">{c.subjectName}</p>
                  {c.groupCode && <Badge tone="gray">{c.groupCode}</Badge>}
                </div>
                {c.teacherName && (
                  <div className="flex items-center gap-2">
                    <Avatar name={c.teacherName} className="size-8 text-sm" />
                    <span className="text-sm text-muted-foreground">{c.teacherName}</span>
                  </div>
                )}
              </li>
            ))}
          </ul>
        )}
      </QueryState>
    </section>
  )
}
