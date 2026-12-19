import { Award, FolderKanban, Megaphone, Sparkles } from 'lucide-react'
import { Link } from 'react-router'
import { useFeed } from '@/api/generated/feed/feed'
import { useCourses } from '@/api/generated/progress/progress'
import { useMy } from '@/api/generated/tasks/tasks'
import { useAuth } from '@/auth/use-auth'
import { ROLE_LABELS } from '@/auth/roles'
import { EmptyState, QueryState, Skeleton } from '@/components/states'
import { Avatar } from '@/components/ui/avatar'
import { Badge } from '@/components/ui/badge'
import { Card, CardHeader } from '@/components/ui/card'
import { formatDayMonth } from '@/lib/format'
import { averageScore, bestCourses, completedWorks, myPosts, scorePercent } from '@/lib/portfolio'
import { clampPercent } from '@/lib/progress'

const KIND_LABELS: Record<string, string> = { GROUP: 'Групповой проект', TEACHER: 'Задание преподавателя' }

/**
 * «Портфолио»: a live page assembled from data already in FLOW, with no extra tables.
 * Best results come from /api/progress/courses, finished work from /api/tasks/my,
 * posts from /api/feed. It updates by itself as the student studies.
 */
export function PortfolioPage() {
  const { user, role } = useAuth()
  const isStudent = role === 'STUDENT'
  const courses = useCourses({ query: { enabled: isStudent } })
  const tasks = useMy({ done: true, page: 0, size: 100 }, { query: { enabled: isStudent } })
  const feed = useFeed({ scope: 'ALL', page: 0, size: 100 })

  const average = courses.data ? averageScore(courses.data) : null
  const allWorks = tasks.data ? completedWorks(tasks.data.items ?? [], Infinity) : []
  const allPosts = feed.data ? myPosts(feed.data.items ?? [], user?.id, Infinity) : []
  const works = allWorks.slice(0, 6)
  const posts = allPosts.slice(0, 5)

  return (
    <div className="flex flex-col gap-5">
      <h1 className="text-2xl font-bold">Портфолио</h1>

      <Card className="flex flex-col gap-4 sm:flex-row sm:items-center">
        <Avatar name={user?.fullName ?? ''} className="size-16 text-2xl" />
        <div className="min-w-0 flex-1">
          <p className="text-lg font-semibold break-words">{user?.fullName}</p>
          <p className="text-sm text-muted-foreground">{role ? ROLE_LABELS[role] : ''}</p>
          <p className="mt-1 flex items-center gap-1 text-xs text-muted-foreground">
            <Sparkles className="size-3.5 text-primary" aria-hidden />
            Собирается автоматически из оценок, сданных работ и публикаций
          </p>
        </div>
        {isStudent && (
          <dl className="grid grid-cols-3 gap-3 text-center sm:w-80">
            <Stat label="Средний балл" value={courses.isPending ? undefined : average === null ? '—' : `${average}%`} />
            <Stat label="Работ сдано" value={tasks.isPending ? undefined : String(allWorks.length)} />
            <Stat label="Публикаций" value={feed.isPending ? undefined : String(allPosts.length)} />
          </dl>
        )}
      </Card>

      {isStudent ? (
        <div className="grid grid-cols-1 gap-5 lg:grid-cols-2 [&>*]:min-w-0">
          <Card>
            <CardHeader title="Лучшие результаты" />
            <QueryState
              query={courses}
              isEmpty={(c) => bestCourses(c).length === 0}
              empty={<EmptyState icon={<Award className="size-6" />} title="Оценок пока нет" description="Результаты появятся после первых проверенных работ." />}
            >
              {(c) => (
                <ul className="flex flex-col gap-3">
                  {bestCourses(c).map((course, i) => (
                    <li key={course.courseId} className="flex items-center gap-3 rounded-card bg-surface p-3 shadow-sm">
                      <span className="grid size-9 shrink-0 place-items-center rounded-full bg-primary-soft font-bold text-primary">
                        {i + 1}
                      </span>
                      <p className="min-w-0 flex-1 truncate font-medium">{course.subjectName}</p>
                      <span className="text-lg font-bold text-primary">{clampPercent(course.myScorePercent)}%</span>
                    </li>
                  ))}
                </ul>
              )}
            </QueryState>
          </Card>

          <Card>
            <CardHeader title="Выполненные работы" action={<Link to="/tasks" className="text-sm text-primary">Все задачи ›</Link>} />
            <QueryState
              query={tasks}
              isEmpty={(t) => completedWorks(t.items ?? []).length === 0}
              empty={<EmptyState icon={<FolderKanban className="size-6" />} title="Сданных работ пока нет" description="Здесь появятся принятые задания и групповые проекты." />}
            >
              {() => (
                <ul className="flex flex-col gap-3">
                  {works.map((t) => {
                    const percent = scorePercent(t)
                    return (
                      <li key={t.taskId} className="flex flex-col gap-1 rounded-card bg-surface p-3 shadow-sm">
                        <div className="flex items-start justify-between gap-2">
                          <p className="min-w-0 font-medium break-words">{t.title}</p>
                          {percent !== null && (
                            <span className="shrink-0 font-semibold text-primary">
                              {t.score} / {t.maxScore}
                            </span>
                          )}
                        </div>
                        <div className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
                          <Badge>{KIND_LABELS[t.kind ?? ''] ?? 'Задание'}</Badge>
                          {t.subjectName && <span>{t.subjectName}</span>}
                          {t.deadline && <span>· {formatDayMonth(t.deadline)}</span>}
                        </div>
                      </li>
                    )
                  })}
                </ul>
              )}
            </QueryState>
          </Card>
        </div>
      ) : (
        <Card>
          <EmptyState
            icon={<Award className="size-6" />}
            title="Портфолио собирается для студентов"
            description="Оценки и сданные работы есть только у студентов. Ваши публикации — ниже."
          />
        </Card>
      )}

      <Card>
        <CardHeader title="Мои публикации" action={<Link to="/feed" className="text-sm text-primary">В ленту ›</Link>} />
        <QueryState
          query={feed}
          isEmpty={(f) => myPosts(f.items ?? [], user?.id).length === 0}
          empty={<EmptyState icon={<Megaphone className="size-6" />} title="Публикаций пока нет" description="Поделитесь проектом в ленте, и он появится здесь." />}
        >
          {() => (
            <ul className="flex flex-col gap-3">
              {posts.map((p) => (
                <li key={p.id} className="rounded-card bg-surface p-3 shadow-sm">
                  <p className="line-clamp-3 break-words whitespace-pre-line">{p.body}</p>
                  <p className="mt-1 text-xs text-muted-foreground">
                    {formatDayMonth(p.createdAt)} · ♥ {p.likes ?? 0} · комментариев {p.comments ?? 0}
                  </p>
                </li>
              ))}
            </ul>
          )}
        </QueryState>
      </Card>
    </div>
  )
}

function Stat({ label, value }: { label: string; value: string | undefined }) {
  return (
    <div className="rounded-card bg-surface p-2 shadow-sm">
      <dt className="text-[11px] text-muted-foreground">{label}</dt>
      <dd className="text-lg font-bold">{value ?? <Skeleton className="mx-auto mt-1 h-5 w-10" />}</dd>
    </div>
  )
}
