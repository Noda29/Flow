import { fireEvent, screen, within } from '@testing-library/react'
import type { RiskRadarResponse } from '@/api/generated/model'
import { mutationResult, queryResult, renderScreen } from '@/test/render'
import { RiskRadarView } from './risk-radar'

let radar = queryResult<RiskRadarResponse>({ isPending: true })
const useGetRiskRadar = vi.fn((_params?: unknown) => radar)
let openDirect = mutationResult()
let openDirectOptions: { mutation?: { onSuccess?: (res: { chatId?: number }) => Promise<void> | void } } = {}
const navigate = vi.fn()

vi.mock('@/api/generated/assistant/assistant', () => ({ useGetRiskRadar: (params: unknown) => useGetRiskRadar(params) }))
vi.mock('@/api/generated/admin-groups/admin-groups', () => ({
  useAdminGroups: () => queryResult({ data: { items: [{ id: 7, code: 'D-23-3' }] } }),
}))
vi.mock('@/api/generated/community/community', () => ({
  getChatsQueryKey: () => ['/api/community/chats'],
  useOpenDirect: (options: typeof openDirectOptions) => {
    openDirectOptions = options
    return openDirect
  },
}))
vi.mock('react-router', async (importOriginal) => ({ ...(await importOriginal<object>()), useNavigate: () => navigate }))

const DATA: RiskRadarResponse = {
  summary: { totalStudents: 3, criticalCount: 1, attentionCount: 1, okCount: 1 },
  students: [
    {
      studentId: 11,
      fullName: 'Бека Асанов',
      email: 'beka@flow.kg',
      groupCode: 'D-23-2',
      highRiskTasksCount: 2,
      maxRiskProbability: 0.91,
      attendancePercent: 55,
      tuitionDebt: 30000,
      currency: 'KGS',
      riskStatus: 'CRITICAL',
      factors: ['2 задачи с высоким риском', 'Посещаемость 55%', 'Долг 30 000 KGS'],
    },
    {
      studentId: 12,
      fullName: 'Анна Ким',
      email: 'anna@flow.kg',
      groupCode: 'D-23-2',
      highRiskTasksCount: 1,
      maxRiskProbability: 0.7,
      tuitionDebt: 0,
      currency: 'KGS',
      riskStatus: 'ATTENTION',
      factors: ['1 задача с высоким риском'],
    },
    {
      studentId: 13,
      fullName: 'Вика Ли',
      email: 'vika@flow.kg',
      groupCode: 'D-23-2',
      maxRiskProbability: 0.1,
      attendancePercent: 96,
      tuitionDebt: 0,
      riskStatus: 'OK',
      factors: [],
    },
  ],
}

describe('RiskRadarView', () => {
  beforeEach(() => {
    openDirect = mutationResult()
    navigate.mockReset()
  })

  it('should_show_skeleton_empty_and_error_states_when_radar_loads', () => {
    radar = queryResult({ isPending: true })
    const { unmount } = renderScreen(<RiskRadarView isAdmin={false} />)
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
    unmount()
    radar = queryResult({ data: { summary: {}, students: [] } })
    const second = renderScreen(<RiskRadarView isAdmin={false} />)
    expect(screen.getByText('Студентов нет')).toBeInTheDocument()
    second.unmount()
    radar = queryResult({ isError: true })
    renderScreen(<RiskRadarView isAdmin={false} />)
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_show_counters_cards_and_factors_when_loaded', () => {
    radar = queryResult({ data: DATA })
    renderScreen(<RiskRadarView isAdmin={false} />)
    const filters = screen.getByRole('group', { name: 'Фильтр по статусу' })
    expect(within(filters).getByRole('button', { name: /Критично/ })).toHaveTextContent('1')
    expect(screen.getByText('Бека Асанов')).toBeInTheDocument()
    expect(screen.getByText('91%')).toBeInTheDocument()
    expect(screen.getByText('55%')).toBeInTheDocument()
    expect(screen.getByText('—')).toBeInTheDocument()
    expect(screen.getByText('2 задачи с высоким риском')).toBeInTheDocument()
    expect(screen.queryByRole('combobox', { name: 'Группа' })).not.toBeInTheDocument()
  })

  it('should_keep_only_chosen_status_when_filter_is_clicked', () => {
    radar = queryResult({ data: DATA })
    renderScreen(<RiskRadarView isAdmin={false} />)
    fireEvent.click(screen.getByRole('button', { name: /Внимание/ }))
    expect(screen.getByText('Анна Ким')).toBeInTheDocument()
    expect(screen.queryByText('Бека Асанов')).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: /Внимание/ }))
    expect(screen.getByText('Бека Асанов')).toBeInTheDocument()
  })

  it('should_open_direct_chat_and_go_to_community_when_write_is_clicked', async () => {
    radar = queryResult({ data: DATA })
    renderScreen(<RiskRadarView isAdmin={false} />)
    fireEvent.click(screen.getAllByRole('button', { name: /Написать в чат/ })[0])
    expect(openDirect.mutate).toHaveBeenCalledWith({ data: { userId: 11 } })
    await openDirectOptions.mutation?.onSuccess?.({ chatId: 5 })
    expect(navigate).toHaveBeenCalledWith('/community', { state: { chatId: 5 } })

    navigate.mockReset()
    await openDirectOptions.mutation?.onSuccess?.({})
    expect(navigate).not.toHaveBeenCalled()
  })

  it('should_disable_write_button_when_pending_and_show_error_when_failed', () => {
    radar = queryResult({ data: DATA })
    openDirect = mutationResult({ isPending: true })
    const { unmount } = renderScreen(<RiskRadarView isAdmin={false} />)
    for (const button of screen.getAllByRole('button', { name: /Написать в чат/ })) {
      expect(button).toBeDisabled()
    }
    unmount()

    openDirect = mutationResult({ isError: true })
    renderScreen(<RiskRadarView isAdmin={false} />)
    expect(screen.getAllByRole('alert')[0]).toHaveTextContent('Не удалось открыть чат')
  })

  it('should_request_chosen_group_and_reset_filter_when_admin_selects_it', () => {
    radar = queryResult({ data: DATA })
    renderScreen(<RiskRadarView isAdmin />)
    fireEvent.click(screen.getByRole('button', { name: /Внимание/ }))
    expect(screen.queryByText('Бека Асанов')).not.toBeInTheDocument()

    fireEvent.change(screen.getByRole('combobox', { name: 'Группа' }), { target: { value: '7' } })
    expect(useGetRiskRadar).toHaveBeenLastCalledWith({ groupId: 7 })
    expect(screen.getByText('Бека Асанов')).toBeInTheDocument()
  })
})
