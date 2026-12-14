import { fireEvent, screen } from '@testing-library/react'
import type { ActionResponse, PlanResponse, ReplyResponse, RiskResponse } from '@/api/generated/model'
import { mutationResult, queryResult, renderScreen } from '@/test/render'
import { AssistantPage } from './assistant-page'

let risks = queryResult<RiskResponse[]>({ isPending: true })
let plan = queryResult<PlanResponse>({ isPending: true })
let actions = queryResult<ActionResponse[]>({ data: [] })
const usePlan = vi.fn((_params?: unknown) => plan)
let execute = mutationResult()
vi.mock('@/api/generated/assistant/assistant', () => ({
  useRisks: () => risks,
  usePlan: (params: unknown) => usePlan(params),
  useActions: () => actions,
  useExecute: () => execute,
}))

describe('AssistantPage', () => {
  beforeEach(() => {
    execute = mutationResult()
    plan = queryResult({ data: { days: [], unplanned: [] } })
    actions = queryResult({ data: [] })
  })

  it('should_show_skeleton_and_retry_when_risks_load_or_fail', () => {
    risks = queryResult({ isPending: true })
    const { unmount } = renderScreen(<AssistantPage />)
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
    unmount()
    risks = queryResult({ isError: true })
    renderScreen(<AssistantPage />)
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_show_empty_state_when_no_open_tasks', () => {
    risks = queryResult({ data: [] })
    renderScreen(<AssistantPage />)
    expect(screen.getByText('Открытых задач нет')).toBeInTheDocument()
  })

  it('should_show_probability_and_level_when_risks_are_loaded', () => {
    risks = queryResult({
      data: [{ assignmentId: 1, taskId: 1, title: 'Курсовая', deadline: '2030-01-01T10:00:00Z', probability: 0.83, level: 'HIGH' }],
    })
    renderScreen(<AssistantPage />)
    expect(screen.getByText('Курсовая')).toBeInTheDocument()
    expect(screen.getByText('83%')).toBeInTheDocument()
    expect(screen.getByText('Высокий риск')).toBeInTheDocument()
  })

  it('should_request_plan_by_deadline_when_mode_is_switched', () => {
    risks = queryResult({ data: [] })
    renderScreen(<AssistantPage />)
    expect(usePlan).toHaveBeenLastCalledWith({ mode: 'HIGHEST_RISK' })
    fireEvent.click(screen.getByRole('button', { name: 'Сначала ближайший срок' }))
    expect(usePlan).toHaveBeenLastCalledWith({ mode: 'EARLIEST_DEADLINE' })
  })

  it('should_warn_when_planned_task_does_not_fit_before_deadline', () => {
    risks = queryResult({ data: [] })
    plan = queryResult({
      data: { days: [{ day: '2030-01-02', entries: [{ assignmentId: 1, title: 'Диплом', fitsBeforeDeadline: false }] }], unplanned: [] },
    })
    renderScreen(<AssistantPage />)
    expect(screen.getByText('Диплом')).toBeInTheDocument()
    expect(screen.getByText('Не успеть до срока')).toBeInTheDocument()
  })

  it('should_execute_command_and_show_reply_when_action_is_clicked', () => {
    risks = queryResult({ data: [] })
    actions = queryResult({ data: [{ id: 'what-first', title: 'С чего начать?', description: 'Самое срочное' }] })
    execute = mutationResult({ data: { actionId: 'what-first', message: 'Начни с курсовой', items: [{ title: 'Курсовая', tag: 'HIGH' }] } as ReplyResponse })
    renderScreen(<AssistantPage />)
    fireEvent.click(screen.getByRole('button', { name: /С чего начать/ }))
    expect(execute.mutate).toHaveBeenCalledWith({ actionId: 'what-first' })
    expect(screen.getByText('Начни с курсовой')).toBeInTheDocument()
  })
})
