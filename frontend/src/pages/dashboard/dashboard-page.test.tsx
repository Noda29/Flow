import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import type { DashboardResponse } from '@/api/generated/model'
import type { Role } from '@/auth/roles'
import { DashboardPage } from './dashboard-page'

let role: Role | undefined = 'STUDENT'
vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ role }) }))

let response: { data?: DashboardResponse; isPending: boolean; isError: boolean } = { isPending: true, isError: false }
vi.mock('@/api/generated/dashboard/dashboard', () => ({
  useDashboard: () => ({ ...response, refetch: vi.fn() }),
}))
// Recharts needs real layout; the ring itself is covered by progress.test.ts.
vi.mock('@/components/charts/progress-ring', () => ({
  ProgressRing: ({ done, total }: { done: number; total: number }) => <p>ring {done}/{total}</p>,
}))

const renderPage = () =>
  render(
    <MemoryRouter>
      <DashboardPage />
    </MemoryRouter>,
  )

describe('DashboardPage', () => {
  it('should_show_skeleton_when_dashboard_is_loading', () => {
    response = { isPending: true, isError: false }
    renderPage()
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
  })

  it('should_show_retry_when_request_failed', () => {
    response = { isPending: false, isError: true }
    renderPage()
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_show_student_blocks_and_risk_when_role_is_student', () => {
    role = 'STUDENT'
    response = {
      isPending: false,
      isError: false,
      data: {
        role: 'STUDENT',
        sections: ['SCHEDULE', 'MY_TASKS', 'CHATS', 'UPCOMING', 'PROGRESS', 'RISKS'],
        todaySchedule: [],
        myTasks: [
          { taskId: 1, title: 'Сдать отчёт', status: 'IN_PROGRESS', deadline: '2030-01-01T10:00:00Z' },
          { taskId: 2, title: 'Старый долг', status: 'TODO', deadline: '2020-01-01T10:00:00Z' },
        ],
        chats: [],
        upcoming: [],
        monthProgress: { done: 17, total: 5, percent: 340 },
        highRiskTasks: 2,
      },
    }
    renderPage()
    expect(screen.getByRole('heading', { name: 'Мои задачи' })).toBeInTheDocument()
    expect(screen.getByText('Сдать отчёт')).toBeInTheDocument()
    // only the task whose deadline has passed gets the badge
    expect(screen.getAllByText('Просрочено')).toHaveLength(1)
    expect(screen.getByText('Просрочено').closest('li')).toHaveTextContent('Старый долг')
    expect(screen.getByText('В процессе')).toBeInTheDocument()
    expect(screen.getByText(/2 задачи с высоким риском/)).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Задачи группам' })).not.toBeInTheDocument()
    // the «Мой прогресс» card appears exactly once (mockup had duplicates)
    expect(screen.getAllByRole('heading', { name: 'Мой прогресс' })).toHaveLength(1)
    expect(screen.getByRole('link', { name: /Начать чат/ })).toHaveAttribute('href', '/assistant')
  })

  it('should_show_authored_tasks_and_hide_progress_when_role_is_teacher', () => {
    role = 'TEACHER'
    response = {
      isPending: false,
      isError: false,
      data: {
        role: 'TEACHER',
        sections: ['SCHEDULE', 'AUTHORED_TASKS', 'CHATS', 'UPCOMING'],
        todaySchedule: [],
        authoredTasks: [{ taskId: 7, title: 'Перевод статьи', assigned: 5, done: 17 }],
        chats: [],
        upcoming: [],
      },
    }
    renderPage()
    expect(screen.getByRole('heading', { name: 'Задачи группам' })).toBeInTheDocument()
    expect(screen.getByText('5 из 5')).toBeInTheDocument() // «17 из 5» is impossible
    expect(screen.queryByRole('heading', { name: 'Мои задачи' })).not.toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Мой прогресс' })).not.toBeInTheDocument()
    // the assistant is a student screen: no dead «Начать чат» for other roles
    expect(screen.queryByRole('link', { name: /Начать чат/ })).not.toBeInTheDocument()
  })

  it('should_hide_progress_and_assistant_when_role_is_admin', () => {
    role = 'ADMIN'
    response = {
      isPending: false,
      isError: false,
      data: {
        role: 'ADMIN',
        sections: ['UPCOMING'],
        upcoming: [],
      },
    }
    renderPage()
    expect(screen.queryByRole('heading', { name: 'Мой прогресс' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Подробнее' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: /Начать чат/ })).not.toBeInTheDocument()
  })
})
