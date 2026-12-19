import { useQueryClient } from '@tanstack/react-query'
import { MessageCircle } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { useAdminGroups } from '@/api/generated/admin-groups/admin-groups'
import { useGetRiskRadar } from '@/api/generated/assistant/assistant'
import { getChatsQueryKey, useOpenDirect } from '@/api/generated/community/community'
import type { RadarStudentResponse, RadarStudentResponseRiskStatus } from '@/api/generated/model'
import { EmptyState, QueryState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { attendanceTone, formatMoney, formatPercent } from '@/lib/format'
import { cn } from '@/lib/utils'
import { ReasonChips } from './reason-chips'
import { RADAR_STATUSES } from './risk-levels'
import { useI18n } from '@/i18n/use-i18n'

const STATUS_ORDER: RadarStudentResponseRiskStatus[] = ['CRITICAL', 'ATTENTION', 'OK']
const ALL_GROUPS = { page: 0, size: 100 } as const

/**
 * «Радар рисков» (curators and administrators): students of the visible groups, the most urgent first, with ML risk,
 * attendance, tuition debt and the factors behind the status. A curator sees their own groups; an administrator
 * can narrow the radar to one group.
 */
export function RiskRadarView({ isAdmin }: { isAdmin: boolean }) {
  const [groupId, setGroupId] = useState<number | undefined>()
  const [filter, setFilter] = useState<RadarStudentResponseRiskStatus | undefined>()
  const query = useGetRiskRadar(groupId === undefined ? undefined : { groupId })
  const groups = useAdminGroups(ALL_GROUPS, { query: { enabled: isAdmin } })
  const { t } = useI18n()

  return (
    <Card className="flex flex-col gap-4 xl:col-span-2">
      <div className="flex flex-wrap items-center gap-3">
        <h2 className="mr-auto text-lg font-semibold">{t('radar.title')}</h2>
        {isAdmin && (
          <select
            aria-label={t('radar.group')}
            className="rounded-control bg-surface-muted px-3 py-2 text-sm"
            value={groupId ?? ''}
            onChange={(e) => {
              setGroupId(e.target.value === '' ? undefined : Number(e.target.value))
              setFilter(undefined)
            }}
          >
            <option value="">{t('radar.allGroups')}</option>
            {(groups.data?.items ?? []).map((g) => (
              <option key={g.id} value={g.id}>
                {g.code}
              </option>
            ))}
          </select>
        )}
      </div>
      <QueryState
        query={query}
        isEmpty={(radar) => (radar.students ?? []).length === 0}
        empty={<EmptyState title={t('radar.empty')} description={t('radar.emptyHint')} />}
      >
        {(radar) => {
          const summary = radar.summary ?? {}
          const counts: Record<RadarStudentResponseRiskStatus, number> = {
            CRITICAL: summary.criticalCount ?? 0,
            ATTENTION: summary.attentionCount ?? 0,
            OK: summary.okCount ?? 0,
          }
          const students = (radar.students ?? []).filter((s) => filter === undefined || s.riskStatus === filter)
          return (
            <>
              <div role="group" aria-label={t('radar.statusFilter')} className="grid grid-cols-3 gap-2">
                {STATUS_ORDER.map((status) => (
                  <button
                    key={status}
                    type="button"
                    aria-pressed={filter === status}
                    onClick={() => setFilter(filter === status ? undefined : status)}
                    className={cn(
                      'flex min-w-0 flex-col items-center rounded-control bg-surface p-3 shadow-sm transition',
                      filter === status && 'ring-2 ring-primary',
                    )}
                  >
                    <span className="text-2xl font-bold">{counts[status]}</span>
                    <Badge tone={RADAR_STATUSES[status].tone}>{RADAR_STATUSES[status].label}</Badge>
                  </button>
                ))}
              </div>
              {students.length === 0 ? (
                <EmptyState title={t('radar.noneWithStatus')} />
              ) : (
                <ul className="grid grid-cols-1 gap-3 lg:grid-cols-2">
                  {students.map((s) => (
                    <RadarStudentCard key={s.studentId} student={s} />
                  ))}
                </ul>
              )}
            </>
          )
        }}
      </QueryState>
    </Card>
  )
}

function RadarStudentCard({ student: s }: { student: RadarStudentResponse }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const open = useOpenDirect({
    mutation: {
      onSuccess: async (res) => {
        await queryClient.invalidateQueries({ queryKey: getChatsQueryKey() })
        if (res.chatId !== undefined) {
          navigate('/community', { state: { chatId: res.chatId } })
        }
      },
    },
  })
  const status = RADAR_STATUSES[s.riskStatus ?? 'OK']
  const { t } = useI18n()
  const debt = s.tuitionDebt ?? 0

  return (
    <li className="flex min-w-0 flex-col gap-3 rounded-control bg-surface p-4 shadow-sm">
      <div className="flex items-start gap-2">
        <div className="min-w-0 flex-1">
          <p className="truncate font-semibold">{s.fullName}</p>
          <p className="truncate text-xs text-muted-foreground">
            {s.groupCode} · {s.email}
          </p>
        </div>
        <Badge tone={status.tone}>{status.label}</Badge>
      </div>
      <dl className="grid grid-cols-3 gap-2 text-sm">
        <div className="min-w-0">
          <dt className="text-xs text-muted-foreground">{t('radar.mlRisk')}</dt>
          <dd className="font-semibold">{Math.round((s.maxRiskProbability ?? 0) * 100)}%</dd>
        </div>
        <div className="min-w-0">
          <dt className="text-xs text-muted-foreground">{t('radar.attendance')}</dt>
          <dd>
            <Badge tone={attendanceTone(s.attendancePercent)}>{formatPercent(s.attendancePercent)}</Badge>
          </dd>
        </div>
        <div className="min-w-0">
          <dt className="text-xs text-muted-foreground">{t('radar.debt')}</dt>
          <dd className={cn('truncate font-semibold', debt > 0 && 'text-danger')}>{debt > 0 ? formatMoney(debt, s.currency) : t('radar.noDebt')}</dd>
        </div>
      </dl>
      <ReasonChips kind="factor" reasons={s.factors} label={t('radar.factors')} />
      <Button
        size="sm"
        variant="soft"
        className="self-start"
        disabled={open.isPending || s.studentId === undefined}
        onClick={() => open.mutate({ data: { userId: s.studentId! } })}
      >
        <MessageCircle className="size-4" /> {t('radar.message')}
      </Button>
      {open.isError && (
        <p role="alert" className="text-sm text-danger">
          {t('radar.openError')}
        </p>
      )}
    </li>
  )
}
