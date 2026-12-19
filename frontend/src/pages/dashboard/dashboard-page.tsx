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
import { useI18n } from '@/i18n/use-i18n'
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
  const { t } = useI18n()
  return (
    <section className={`flex flex-col justify-center gap-5 px-2 py-6 sm:px-8 ${className ?? ''}`}>
      <h1 className="text-[2rem] leading-[1.05] font-extrabold tracking-tight break-words uppercase min-[400px]:text-4xl sm:text-6xl">
        {t('dashboard.hero.create')}
        <br />
        <span className="text-primary">{t('dashboard.hero.learn')}</span> {t('dashboard.hero.grow')}
      </h1>
      <p className="max-w-sm text-sm text-muted-foreground">
        {t('dashboard.hero.text')}
      </p>
      <div className="flex flex-wrap gap-3">
        <Link to="/learning" className={buttonVariants()}>
          {t('dashboard.startLearning')} <ArrowRight className="size-4" />
        </Link>
        <Link to="/tasks" className={buttonVariants({ variant: 'outline' })}>
          {t('dashboard.myTasks')}
        </Link>
      </div>
    </section>
  )
}

function ScheduleWidget({ lessons }: { lessons: NonNullable<DashboardResponse['todaySchedule']> }) {
  const { t } = useI18n()
  return (
    <Card>
      <CardHeader title={t('dashboard.todaySchedule')} action={<MoreLink to="/learning">{t('dashboard.fullSchedule')}</MoreLink>} />
      {lessons.length === 0 ? (
        <p className="py-6 text-center text-sm text-muted-foreground">{t('dashboard.noLessons')}</p>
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
  const { t } = useI18n()
  return (
    <Card>
      <CardHeader title={t('dashboard.myProgress')} action={<MoreLink to="/progress">{t('dashboard.more')}</MoreLink>} />
      {d.monthProgress ? (
        <ProgressRing done={d.monthProgress.done} total={d.monthProgress.total} caption={t('dashboard.progressCaption')} />
      ) : (
        <p className="py-6 text-center text-sm text-muted-foreground">{t('dashboard.noProgress')}</p>
      )}
    </Card>
  )
}

function AssistantBanner({ highRisk }: { highRisk: number }) {
  const { t } = useI18n()
  return (
    <section className="relative flex flex-col gap-4 overflow-hidden rounded-card bg-gradient-to-r from-primary to-[#8b84ff] p-5 text-primary-foreground shadow-card sm:flex-row sm:items-center xl:col-span-3">
      <Mascot className="hidden w-20 sm:block" />
      <div className="flex-1">
        <p className="text-lg font-semibold">{t('dashboard.assistant')}</p>
        {highRisk > 0 ? (
          <p className="mt-1 flex items-center gap-2 text-sm">
            <AlertTriangle className="size-4" aria-hidden />
            {t('dashboard.highRisk', { n: highRisk })}
          </p>
        ) : (
          <p className="mt-1 text-sm opacity-90">{t('dashboard.assistantHint')}</p>
        )}
      </div>
      <Link to="/assistant" className={buttonVariants({ variant: 'outline', className: 'border-0 text-primary' })}>
        {t('dashboard.startChat')} <ArrowRight className="size-4" />
      </Link>
    </section>
  )
}

function DashboardSkeleton() {
  const { t } = useI18n()
  return (
    <div role="status" aria-label={t('state.loading')} className="grid gap-5 xl:grid-cols-3">
      <Skeleton className="h-64 xl:col-span-2" />
      <Skeleton className="h-64" />
      <Skeleton className="h-56" />
      <Skeleton className="h-56" />
      <Skeleton className="h-56" />
    </div>
  )
}
