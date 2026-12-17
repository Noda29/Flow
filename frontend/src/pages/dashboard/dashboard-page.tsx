import { AlertTriangle, ArrowRight } from 'lucide-react'
import { Link } from 'react-router'
import { useDashboard } from '@/api/generated/dashboard/dashboard'
import type { DashboardResponse, DashboardResponseSectionsItem } from '@/api/generated/model'
import { canAccess } from '@/auth/roles'
import { useAuth } from '@/auth/use-auth'
import { ProgressRing } from '@/components/charts/progress-ring'
import { LessonRow } from '@/components/lesson-row'
import { Mascot } from '@/components/mascot'
import { ErrorState, Skeleton } from '@/components/states'
import { buttonVariants } from '@/components/ui/button-variants'
import { MoreLink } from '@/components/more-link'
import { Card, CardHeader } from '@/components/ui/card'
import { ChatsWidget, EventsWidget, TasksWidget } from './widgets'

/** docs/design/dashboard.jpg — «Главная». All blocks come from one request (DashboardFacade). */
export function DashboardPage() {
  const query = useDashboard()
  const { role } = useAuth()

  if (query.isPending) return <DashboardSkeleton />
  if (query.isError || !query.data) return <ErrorState onRetry={() => query.refetch()} />

  const d = query.data
  const has = (section: DashboardResponseSectionsItem) => d.sections?.includes(section) ?? false

  return (
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-3 [&>*]:min-w-0">
      <Hero className="xl:col-span-2" />

      {/* Only roles with their own progress (PROGRESS section) get the card: /progress is closed to the rest. */}
      {has('SCHEDULE') ? (
        <ScheduleWidget lessons={d.todaySchedule ?? []} />
      ) : (
        has('PROGRESS') && <ProgressWidget d={d} />
      )}

      {has('MY_TASKS') && <TasksWidget tasks={d.myTasks ?? []} />}
      {has('AUTHORED_TASKS') && <TasksWidget authored={d.authoredTasks ?? []} />}
      {has('CHATS') && <ChatsWidget chats={d.chats ?? []} />}
      {has('UPCOMING') && <EventsWidget events={d.upcoming ?? []} />}
      {has('SCHEDULE') && has('PROGRESS') && <ProgressWidget d={d} />}

      {/* /assistant is a student screen: for other roles «Начать чат» would only bounce back here. */}
      {canAccess(role, 'assistant') && <AssistantBanner highRisk={has('RISKS') ? (d.highRiskTasks ?? 0) : 0} />}
    </div>
  )
}

function Hero({ className }: { className?: string }) {
  return (
    <section className={`flex flex-col justify-center gap-5 px-2 py-6 sm:px-8 ${className ?? ''}`}>
      <h1 className="text-[2rem] leading-[1.05] font-extrabold tracking-tight break-words uppercase min-[400px]:text-4xl sm:text-6xl">
        Создавай
        <br />
        <span className="text-primary">Учись</span> развивайся
      </h1>
      <p className="max-w-sm text-sm text-muted-foreground">
        Твоё пространство для идей, знаний и проектов. Двигайся вперёд вместе с Flow!
      </p>
      <div className="flex flex-wrap gap-3">
        <Link to="/learning" className={buttonVariants()}>
          Начать учиться <ArrowRight className="size-4" />
        </Link>
        <Link to="/tasks" className={buttonVariants({ variant: 'outline' })}>
          Мои задачи
        </Link>
      </div>
    </section>
  )
}

function ScheduleWidget({ lessons }: { lessons: NonNullable<DashboardResponse['todaySchedule']> }) {
  return (
    <Card>
      <CardHeader title="Расписание на сегодня" action={<MoreLink to="/learning">Всё расписание</MoreLink>} />
      {lessons.length === 0 ? (
        <p className="py-6 text-center text-sm text-muted-foreground">Сегодня занятий нет — можно отдохнуть 🎉</p>
      ) : (
        <ul className="flex flex-col gap-2">
          {lessons.map((l, i) => (
            <LessonRow key={`${l.startsAt}-${i}`} compact {...l} />
          ))}
        </ul>
      )}
    </Card>
  )
}

function ProgressWidget({ d }: { d: DashboardResponse }) {
  return (
    <Card>
      <CardHeader title="Мой прогресс" action={<MoreLink to="/progress">Подробнее</MoreLink>} />
      {d.monthProgress ? (
        <ProgressRing done={d.monthProgress.done} total={d.monthProgress.total} caption="задач выполнено в этом месяце" />
      ) : (
        <p className="py-6 text-center text-sm text-muted-foreground">Данных о прогрессе пока нет</p>
      )}
    </Card>
  )
}

function AssistantBanner({ highRisk }: { highRisk: number }) {
  return (
    <section className="relative flex flex-col gap-4 overflow-hidden rounded-card bg-gradient-to-r from-primary to-[#8b84ff] p-5 text-primary-foreground shadow-card sm:flex-row sm:items-center xl:col-span-3">
      <Mascot className="hidden w-20 sm:block" />
      <div className="flex-1">
        <p className="text-lg font-semibold">Твой помощник Флоу</p>
        {highRisk > 0 ? (
          <p className="mt-1 flex items-center gap-2 text-sm">
            <AlertTriangle className="size-4" aria-hidden />
            {highRisk} {pluralTasks(highRisk)} с высоким риском не успеть к сроку
          </p>
        ) : (
          <p className="mt-1 text-sm opacity-90">Подобрать материалы · Составить план · Найти идеи</p>
        )}
      </div>
      <Link to="/assistant" className={buttonVariants({ variant: 'outline', className: 'border-0 text-primary' })}>
        Начать чат <ArrowRight className="size-4" />
      </Link>
    </section>
  )
}

function pluralTasks(n: number): string {
  const mod10 = n % 10
  const mod100 = n % 100
  if (mod10 === 1 && mod100 !== 11) return 'задача'
  if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) return 'задачи'
  return 'задач'
}

function DashboardSkeleton() {
  return (
    <div role="status" aria-label="Загрузка" className="grid gap-5 xl:grid-cols-3">
      <Skeleton className="h-64 xl:col-span-2" />
      <Skeleton className="h-64" />
      <Skeleton className="h-56" />
      <Skeleton className="h-56" />
      <Skeleton className="h-56" />
    </div>
  )
}
