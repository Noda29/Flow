import { render, screen, within } from '@testing-library/react'
import type { UserResponse } from '@/api/generated/model'
import type { Role } from '@/auth/roles'
import { ProfileTab } from './profile-tab'

let role: Role = 'STUDENT'
let user: UserResponse = { id: 12, email: 'begaim@flow.edu', fullName: 'Кенешбекова Бегайым', role: 'STUDENT', groupId: 3 }
vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ role, user }) }))
vi.mock('@/api/generated/schedule/schedule', () => ({
  useMyCourses: () => ({ data: [{ groupCode: 'D-23-2' }] }),
}))

describe('ProfileTab', () => {
  it('should_show_student_id_card_without_national_id_when_user_is_student', () => {
    role = 'STUDENT'
    user = { id: 12, email: 'begaim@flow.edu', fullName: 'Кенешбекова Бегайым', role: 'STUDENT', groupId: 3 }
    render(<ProfileTab />)

    const card = screen.getByRole('article', { name: 'Студенческий билет' })
    expect(within(card).getByText('FLOW-00012')).toBeInTheDocument()
    expect(within(card).getByText('Кенешбекова Бегайым')).toBeInTheDocument()
    expect(within(card).getByText('D-23-2')).toBeInTheDocument()
    expect(within(card).getByTestId('student-id-code').children).toHaveLength(21 * 21)
    expect(card.textContent).not.toMatch(/ИИН|паспорт/i)
  })

  it('should_not_show_student_id_card_when_user_is_teacher', () => {
    role = 'TEACHER'
    user = { id: 7, email: 'aidar@flow.edu', fullName: 'Айдар Асакеев', role: 'TEACHER' }
    render(<ProfileTab />)

    expect(screen.queryByRole('article', { name: 'Студенческий билет' })).not.toBeInTheDocument()
    expect(screen.getByText('Айдар Асакеев', { selector: 'dd' })).toBeInTheDocument()
  })
})
