import { fireEvent, screen } from '@testing-library/react'
import type { CalendarItemResponse } from '@/api/generated/model'
import { mutationResult, queryResult, renderScreen } from '@/test/render'
import { groupByDay, itemTone, monthRange } from './calendar-helpers'
import { CalendarPage } from './calendar-page'

let items = queryResult<CalendarItemResponse[]>({ isPending: true })
const useItems = vi.fn((_params: unknown) => items)
const create = mutationResult()
const remove = mutationResult()
vi.mock('@/api/generated/calendar/calendar', () => ({
  useItems: (params: unknown) => useItems(params),
  useUpcoming: () => queryResult({ data: [] }),
  useCreateEvent: () => create,
  useUpdateEvent: () => mutationResult(),
  useDeleteEvent: () => remove,
  getItemsQueryKey: () => ['/api/calendar'],
  getUpcomingQueryKey: () => ['/api/calendar/upcoming'],
  exportCalendarIcs: vi.fn(),
}))

describe('calendar helpers', () => {
  it('should_cover_whole_month_when_range_is_built', () => {
    expect(monthRange(new Date(2026, 1, 10))).toEqual({ from: '2026-02-01', to: '2026-02-28' })
    expect(monthRange(new Date(2028, 1, 10)).to).toBe('2028-02-29')
  })

  it('should_color_items_by_kind_when_tone_is_chosen', () => {
    expect(itemTone({ itemType: 'LESSON' })).toBe('violet')
    expect(itemTone({ itemType: 'TASK_DEADLINE' })).toBe('red')
    expect(itemTone({ itemType: 'EVENT', subtype: 'COLLEGE' })).toBe('green')
  })

  it('should_group_items_by_local_day_in_time_order', () => {
    const late = { itemType: 'EVENT', sourceId: 2, startsAt: new Date(2026, 4, 20, 15).toISOString() }
    const early = { itemType: 'EVENT', sourceId: 1, startsAt: new Date(2026, 4, 20, 9).toISOString() }
    const next = { itemType: 'EVENT', sourceId: 3, startsAt: new Date(2026, 4, 21, 9).toISOString() }
    const grouped = groupByDay([next, late, early])
    expect(grouped.map(([day]) => day)).toEqual(['2026-05-20', '2026-05-21'])
    expect(grouped[0][1].map((i) => i.sourceId)).toEqual([1, 2])
  })
})

describe('CalendarPage', () => {
  beforeEach(() => {
    create.mutate.mockClear()
    remove.mutate.mockClear()
    useItems.mockClear()
  })

  it('should_request_current_month_with_from_and_to_when_page_opens', () => {
    items = queryResult({ isPending: true })
    renderScreen(<CalendarPage />)
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
    expect(useItems).toHaveBeenLastCalledWith(monthRange(new Date()))
  })

  it('should_offer_ics_export_next_to_new_event_when_page_opens', () => {
    items = queryResult({ data: [] })
    renderScreen(<CalendarPage />)
    expect(screen.getByRole('button', { name: 'Экспорт в календарь (.ics)' })).toBeEnabled()
    expect(screen.getByRole('button', { name: /Новое событие/ })).toBeInTheDocument()
  })

  it('should_request_next_month_when_next_is_clicked', () => {
    items = queryResult({ data: [] })
    renderScreen(<CalendarPage />)
    const now = new Date()
    fireEvent.click(screen.getByRole('button', { name: 'Следующий месяц' }))
    expect(useItems).toHaveBeenLastCalledWith(monthRange(new Date(now.getFullYear(), now.getMonth() + 1, 1)))
  })

  it('should_show_empty_state_and_retry_on_error', () => {
    items = queryResult({ data: [] })
    const { unmount } = renderScreen(<CalendarPage />)
    expect(screen.getByText('В этом месяце событий нет')).toBeInTheDocument()
    unmount()
    items = queryResult({ isError: true })
    renderScreen(<CalendarPage />)
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_allow_deleting_only_events_when_items_are_mixed', () => {
    const at = new Date(2026, 4, 20, 10).toISOString()
    items = queryResult({
      data: [
        { itemType: 'LESSON', sourceId: 1, title: 'Математика', subtype: 'LECTURE', startsAt: at, endsAt: at },
        { itemType: 'EVENT', sourceId: 8, title: 'Субботник', subtype: 'COLLEGE', startsAt: at, endsAt: at },
      ],
    })
    renderScreen(<CalendarPage />)
    expect(screen.queryByRole('button', { name: 'Удалить: Математика' })).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Удалить: Субботник' }))
    expect(remove.mutate).toHaveBeenCalledWith({ eventId: 8 })
  })

  it('should_create_personal_event_when_form_is_submitted', () => {
    items = queryResult({ data: [] })
    renderScreen(<CalendarPage />)
    fireEvent.click(screen.getByRole('button', { name: /Новое событие/ }))
    fireEvent.change(screen.getByLabelText('Название'), { target: { value: 'Встреча' } })
    fireEvent.change(screen.getByLabelText('Начало'), { target: { value: '2026-05-20T10:00' } })
    fireEvent.change(screen.getByLabelText('Конец'), { target: { value: '2026-05-20T11:00' } })
    fireEvent.click(screen.getByRole('button', { name: 'Сохранить' }))
    expect(create.mutate).toHaveBeenCalledWith({
      data: {
        scope: 'PERSONAL',
        title: 'Встреча',
        description: undefined,
        startsAt: new Date('2026-05-20T10:00').toISOString(),
        endsAt: new Date('2026-05-20T11:00').toISOString(),
      },
    })
  })

  it('should_block_saving_when_end_is_before_start', () => {
    items = queryResult({ data: [] })
    renderScreen(<CalendarPage />)
    fireEvent.click(screen.getByRole('button', { name: /Новое событие/ }))
    fireEvent.change(screen.getByLabelText('Название'), { target: { value: 'Встреча' } })
    fireEvent.change(screen.getByLabelText('Начало'), { target: { value: '2026-05-20T12:00' } })
    fireEvent.change(screen.getByLabelText('Конец'), { target: { value: '2026-05-20T11:00' } })
    expect(screen.getByRole('button', { name: 'Сохранить' })).toBeDisabled()
    expect(screen.getByText('Конец должен быть позже начала')).toBeInTheDocument()
  })

  it('should_show_and_prefill_description_when_event_is_edited', () => {
    const at = new Date(2026, 4, 20, 10).toISOString()
    items = queryResult({
      data: [{ itemType: 'EVENT', sourceId: 8, title: 'Субботник', subtype: 'COLLEGE', description: 'Взять перчатки', startsAt: at, endsAt: new Date(2026, 4, 20, 12).toISOString() }],
    })
    renderScreen(<CalendarPage />)
    expect(screen.getByText('Взять перчатки')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Изменить: Субботник' }))
    expect(screen.getByLabelText('Описание')).toHaveValue('Взять перчатки')
  })
})
