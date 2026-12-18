import { Sparkles } from 'lucide-react'
import { useState } from 'react'
import type { PlanMode } from '@/api/generated/model'
import { useActions, useExecute, usePlan, useRisks } from '@/api/generated/assistant/assistant'
import { canAccess } from '@/auth/roles'
import { useAuth } from '@/auth/use-auth'
import { Mascot } from '@/components/mascot'
import { EmptyState, QueryState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardHeader } from '@/components/ui/card'
import { deadlineTone, formatDayMonth, parseLocalDate, formatLongDate } from '@/lib/format'
import { ReasonChips } from './reason-chips'
import { RISK_LEVELS } from './risk-levels'
import { RiskRadarView } from './risk-radar'

const PLAN_MODES: { id: PlanMode; label: string }[] = [
  { id: 'HIGHEST_RISK', label: 'Сначала рискованные' },
  { id: 'EARLIEST_DEADLINE', label: 'Сначала ближайший срок' },
]

/**
 * «Помощник Флоу». Students: ML risk of missing deadlines with its reasons, a day-by-day plan and the assistant's
 * commands. Curators and administrators: the «Радар рисков» of their students.
 */
export function AssistantPage() {
  const { role } = useAuth()
  const staff = canAccess(role, 'riskRadar')
  return (
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-2 [&>*]:min-w-0">
      <header className="flex items-center gap-4 xl:col-span-2">
        <Mascot className="size-20 shrink-0" />
        <div>
          <h1 className="text-2xl font-bold">Помощник Флоу</h1>
          <p className="text-sm text-muted-foreground">
            {staff
              ? 'Покажу, кому из студентов нужна помощь, и почему.'
              : 'Подскажу, какие задачи горят, и помогу распланировать неделю.'}
          </p>
        </div>
      </header>
      {staff ? (
        <RiskRadarView isAdmin={role === 'ADMIN'} />
      ) : (
        <>
          <RisksCard />
          <PlanCard />
          <CommandsCard />
        </>
      )}
    </div>
  )
}

function RisksCard() {
  const query = useRisks()
  return (
    <Card>
      <CardHeader title="Риск срыва дедлайнов" />
      <QueryState
        query={query}
        isEmpty={(risks) => risks.length === 0}
        empty={<EmptyState title="Открытых задач нет" description="Рисков нет: можно отдохнуть." />}
      >
        {(risks) => (
          <ul className="flex flex-col gap-2">
            {risks.map((r) => {
              const level = RISK_LEVELS[r.level ?? 'LOW']
              return (
                <li key={r.assignmentId} className="flex flex-wrap items-center gap-2 rounded-control bg-surface p-3 shadow-sm">
                  <span className="min-w-0 flex-1">
                    <span className="block font-medium break-words">{r.title}</span>
                    {r.deadline && <Badge tone={deadlineTone(r.deadline)}>Срок: {formatDayMonth(r.deadline)}</Badge>}
                  </span>
                  <span className="text-sm font-semibold">{Math.round((r.probability ?? 0) * 100)}%</span>
                  <Badge tone={level.tone}>{level.label}</Badge>
                  {(r.reasons ?? []).length > 0 && (
                    <div className="basis-full">
                      <ReasonChips reasons={r.reasons} />
                    </div>
                  )}
                </li>
              )
            })}
          </ul>
        )}
      </QueryState>
    </Card>
  )
}

function PlanCard() {
  const [mode, setMode] = useState<PlanMode>('HIGHEST_RISK')
  const query = usePlan({ mode })
  return (
    <Card>
      <CardHeader title="План на неделю" />
      <div role="group" aria-label="Порядок плана" className="mb-3 flex flex-wrap gap-2">
        {PLAN_MODES.map((m) => (
          <Button key={m.id} size="sm" variant={m.id === mode ? 'primary' : 'outline'} aria-pressed={m.id === mode} onClick={() => setMode(m.id)}>
            {m.label}
          </Button>
        ))}
      </div>
      <QueryState
        query={query}
        isEmpty={(plan) => (plan.days ?? []).every((d) => (d.entries ?? []).length === 0) && (plan.unplanned ?? []).length === 0}
        empty={<EmptyState title="Планировать нечего" description="Открытых задач нет." />}
      >
        {(plan) => (
          <div className="flex flex-col gap-3">
            {(plan.days ?? [])
              .filter((d) => (d.entries ?? []).length > 0)
              .map((d) => (
                <section key={d.day}>
                  <h3 className="mb-1 text-sm font-semibold text-muted-foreground">{d.day ? formatLongDate(parseLocalDate(d.day)) : ''}</h3>
                  <ul className="flex flex-col gap-1">
                    {(d.entries ?? []).map((e) => (
                      <li key={e.assignmentId} className="flex flex-col gap-1 text-sm">
                        <span className="flex items-center justify-between gap-2">
                          <span className="min-w-0 break-words">{e.title}</span>
                          {!e.fitsBeforeDeadline && <Badge tone="red">Не успеть до срока</Badge>}
                        </span>
                        <ReasonChips reasons={e.reasons} />
                      </li>
                    ))}
                  </ul>
                </section>
              ))}
            {(plan.unplanned ?? []).length > 0 && (
              <section>
                <h3 className="mb-1 text-sm font-semibold text-muted-foreground">Не поместилось в план</h3>
                <ul className="flex flex-col gap-1 text-sm">
                  {(plan.unplanned ?? []).map((e) => (
                    <li key={e.assignmentId} className="flex flex-col gap-1">
                      <span className="break-words">{e.title}</span>
                      <ReasonChips reasons={e.reasons} />
                    </li>
                  ))}
                </ul>
              </section>
            )}
          </div>
        )}
      </QueryState>
    </Card>
  )
}

function CommandsCard() {
  const query = useActions()
  const execute = useExecute()

  return (
    <Card className="xl:col-span-2">
      <CardHeader title="Что умеет Флоу" />
      <QueryState query={query} isEmpty={(actions) => actions.length === 0} empty={<EmptyState title="Команд пока нет" />}>
        {(actions) => (
          <div className="flex flex-wrap gap-2">
            {actions.map((a) => (
              <Button key={a.id} variant="soft" title={a.description} disabled={execute.isPending} onClick={() => execute.mutate({ actionId: a.id! })}>
                <Sparkles className="size-4" /> {a.title}
              </Button>
            ))}
          </div>
        )}
      </QueryState>

      {execute.isError && (
        <p role="alert" className="mt-3 text-sm text-danger">
          Не удалось выполнить команду
        </p>
      )}
      {execute.data && (
        <section aria-label="Ответ Флоу" className="mt-4 rounded-card bg-primary-soft p-4">
          <p className="font-medium">{execute.data.message}</p>
          {(execute.data.items ?? []).length > 0 && (
            <ul className="mt-2 flex flex-col gap-1 text-sm">
              {(execute.data.items ?? []).map((i, idx) => (
                <li key={idx} className="flex flex-wrap items-center gap-2">
                  <span className="font-medium">{i.title}</span>
                  {i.detail && <span className="text-muted-foreground">{i.detail}</span>}
                  {i.tag && <Badge tone="violet">{i.tag}</Badge>}
                </li>
              ))}
            </ul>
          )}
        </section>
      )}
    </Card>
  )
}
