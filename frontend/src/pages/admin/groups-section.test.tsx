import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen } from '@testing-library/react'
import { GroupsSection } from './groups-section'

let groups: { data?: unknown; isPending: boolean; isError: boolean } = { isPending: true, isError: false }
const create = { mutate: vi.fn(), isPending: false, error: null as unknown }
const assign = { mutate: vi.fn(), isPending: false, error: null as unknown }
const unassign = { mutate: vi.fn(), isPending: false, error: null as unknown }
const remove = { mutate: vi.fn(), isPending: false, error: null as unknown }
vi.mock('@/api/generated/admin-groups/admin-groups', () => ({
  useAdminGroups: () => ({ ...groups, refetch: vi.fn() }),
  getAdminGroupsQueryKey: () => ['/api/admin/groups'],
  useCreateGroup: () => create,
  useRename: () => ({ mutate: vi.fn(), isPending: false, error: null }),
  useDeleteGroup: () => remove,
  useAssignCurator: () => assign,
  useRemoveCurator: () => unassign,
}))

const renderSection = () =>
  render(
    <QueryClientProvider client={new QueryClient()}>
      <GroupsSection />
    </QueryClientProvider>,
  )

describe('GroupsSection', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    create.error = null
  })

  it('should_show_skeleton_while_loading', () => {
    groups = { isPending: true, isError: false }
    renderSection()
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
  })

  it('should_show_retry_when_request_failed', () => {
    groups = { isPending: false, isError: true }
    renderSection()
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_show_empty_state_when_there_are_no_groups', () => {
    groups = { isPending: false, isError: false, data: { items: [] } }
    renderSection()
    expect(screen.getByText('Групп пока нет')).toBeInTheDocument()
  })

  it('should_send_trimmed_code_when_group_form_is_submitted', () => {
    groups = { isPending: false, isError: false, data: { items: [] } }
    renderSection()
    fireEvent.change(screen.getByLabelText('Код группы'), { target: { value: ' D-23-2 ' } })
    fireEvent.click(screen.getByRole('button', { name: 'Создать группу' }))
    expect(create.mutate).toHaveBeenCalledWith({ data: { code: 'D-23-2' } }, expect.anything())
  })

  it('should_show_problem_detail_when_backend_rejects_the_group', () => {
    groups = { isPending: false, isError: false, data: { items: [] } }
    create.error = Object.assign(new Error('x'), {
      isAxiosError: true,
      response: { data: { title: 'Conflict', detail: 'Группа D-23-2 уже существует' } },
    })
    renderSection()
    expect(screen.getByRole('alert')).toHaveTextContent('Группа D-23-2 уже существует')
  })

  it('should_assign_curator_by_id_and_offer_removal_when_group_has_one', () => {
    groups = { isPending: false, isError: false, data: { items: [{ id: 7, code: 'D-23-2', curatorId: 3 }] } }
    renderSection()
    expect(screen.getByText('Куратор: #3')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('ID куратора для D-23-2'), { target: { value: '9' } })
    fireEvent.click(screen.getByRole('button', { name: /Назначить/ }))
    expect(assign.mutate).toHaveBeenCalledWith({ groupId: 7, data: { curatorId: 9 } }, expect.anything())
    fireEvent.click(screen.getByRole('button', { name: /Снять куратора/ }))
    expect(unassign.mutate).toHaveBeenCalledWith({ groupId: 7 }, expect.anything())
  })

  it('should_not_delete_group_when_confirmation_is_declined', () => {
    groups = { isPending: false, isError: false, data: { items: [{ id: 7, code: 'D-23-2' }] } }
    vi.spyOn(window, 'confirm').mockReturnValue(false)
    renderSection()
    fireEvent.click(screen.getByRole('button', { name: 'Удалить D-23-2' }))
    expect(remove.mutate).not.toHaveBeenCalled()
  })
})
