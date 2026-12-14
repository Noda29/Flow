import { fireEvent, render, screen } from '@testing-library/react'
import { UsersSection } from './users-section'

const create = { mutate: vi.fn(), isPending: false, isSuccess: false, error: null as unknown, data: undefined as unknown }
vi.mock('@/api/generated/admin-users/admin-users', () => ({ useCreateUser: () => create }))
vi.mock('@/api/generated/admin-groups/admin-groups', () => ({
  useAdminGroups: () => ({ data: { items: [{ id: 5, code: 'D-23-2' }] } }),
}))

const fill = (label: string, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } })

describe('UsersSection', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    create.error = null
  })

  it('should_require_group_only_for_students', () => {
    render(<UsersSection />)
    expect(screen.queryByLabelText('Группа')).not.toBeInTheDocument()
    fill('Роль', 'STUDENT')
    expect(screen.getByLabelText('Группа')).toBeInTheDocument()
    fill('Роль', 'TEACHER')
    expect(screen.queryByLabelText('Группа')).not.toBeInTheDocument()
    expect(screen.getByLabelText('Кафедра')).toBeInTheDocument()
  })

  it('should_create_student_with_group_when_form_is_submitted', () => {
    render(<UsersSection />)
    fill('ФИО', 'Иван Иванов')
    fill('Email', 'ivan@college.kg')
    fill('Пароль', 'secret123')
    fill('Роль', 'STUDENT')
    fill('Группа', '5')
    fireEvent.click(screen.getByRole('button', { name: 'Создать пользователя' }))
    expect(create.mutate).toHaveBeenCalledWith(
      {
        data: { email: 'ivan@college.kg', fullName: 'Иван Иванов', password: 'secret123', role: 'STUDENT', groupId: 5, department: undefined },
      },
      expect.anything(),
    )
  })

  it('should_show_validation_error_from_backend', () => {
    create.error = Object.assign(new Error('x'), {
      isAxiosError: true,
      response: { data: { detail: 'Email уже занят' } },
    })
    render(<UsersSection />)
    expect(screen.getByRole('alert')).toHaveTextContent('Email уже занят')
  })

  it('should_keep_submit_disabled_until_role_is_chosen', () => {
    render(<UsersSection />)
    expect(screen.getByRole('button', { name: 'Создать пользователя' })).toBeDisabled()
  })
})
