import { fireEvent, screen } from '@testing-library/react'
import type { PageResponseAuthoredTaskResponse, PageResponseStudentTaskResponse } from '@/api/generated/model'
import { mutationResult, queryResult, renderScreen } from '@/test/render'
import { TasksPage } from './tasks-page'

let role = 'STUDENT'
vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ role }) }))

let my = queryResult<PageResponseStudentTaskResponse>({ isPending: true })
let authored = queryResult<PageResponseAuthoredTaskResponse>({ isPending: true })
const useMy = vi.fn((_params?: unknown) => my)
const advance = mutationResult()
vi.mock('@/api/generated/tasks/tasks', () => ({
  useMy: (params: unknown) => useMy(params),
  useAuthored: () => authored,
  useAdvance: () => advance,
  useCreatePersonal: () => mutationResult(),
  useCreateTeacherTask: () => mutationResult(),
  useDetails: () => queryResult({ isPending: true }),
  useAccept: () => mutationResult(),
  useSendBack: () => mutationResult(),
  useScore: () => mutationResult(),
  getMyQueryKey: () => ['/api/tasks/my'],
  getAuthoredQueryKey: () => ['/api/tasks/authored'],
  getDetailsQueryKey: (id: number) => [`/api/tasks/${id}`],
}))
vi.mock('@/api/generated/schedule/schedule', () => ({ useMyCourses: () => queryResult({ data: [] }) }))

describe('TasksPage', () => {
  beforeEach(() => {
    role = 'STUDENT'
    advance.mutate.mockClear()
    useMy.mockClear()
  })

  it('should_show_skeleton_when_tasks_are_loading', () => {
    my = queryResult({ isPending: true })
    renderScreen(<TasksPage />)
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
  })

  it('should_show_retry_when_request_failed', () => {
    my = queryResult({ isError: true })
    renderScreen(<TasksPage />)
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_show_empty_state_when_student_has_no_tasks', () => {
    my = queryResult({ data: { items: [] } })
    renderScreen(<TasksPage />)
    expect(screen.getByText('Задач нет')).toBeInTheDocument()
  })

  it('should_start_task_when_student_clicks_take_into_work', () => {
    my = queryResult({
      data: { items: [{ taskId: 5, kind: 'PERSONAL', title: 'Анализ отчётности', status: 'TODO', subjectName: 'Финансы' }] },
    })
    renderScreen(<TasksPage />)
    expect(screen.getByText('Анализ отчётности')).toBeInTheDocument()
    expect(screen.getByText('Не начато')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Взять в работу' }))
    expect(advance.mutate).toHaveBeenCalledWith({ taskId: 5 })
  })

  it('should_offer_submit_for_review_when_course_task_is_in_progress_and_nothing_when_submitted', () => {
    my = queryResult({
      data: {
        items: [
          { taskId: 1, kind: 'TEACHER', title: 'Лаба', status: 'IN_PROGRESS' },
          { taskId: 2, kind: 'TEACHER', title: 'Эссе', status: 'SUBMITTED' },
        ],
      },
    })
    renderScreen(<TasksPage />)
    expect(screen.getAllByRole('button', { name: 'Сдать на проверку' })).toHaveLength(1)
    expect(screen.getByText('На проверке')).toBeInTheDocument()
  })

  it('should_request_only_done_tasks_when_done_filter_is_selected', () => {
    my = queryResult({ data: { items: [] } })
    renderScreen(<TasksPage />)
    fireEvent.click(screen.getByRole('button', { name: 'Выполненные' }))
    expect(useMy).toHaveBeenLastCalledWith(expect.objectContaining({ done: true }))
    fireEvent.click(screen.getByRole('button', { name: 'Групповые' }))
    expect(useMy).toHaveBeenLastCalledWith(expect.objectContaining({ kind: ['GROUP'], done: false }))
  })

  it('should_show_authored_tasks_with_capped_counts_when_role_is_teacher', () => {
    role = 'TEACHER'
    authored = queryResult({ data: { items: [{ taskId: 7, kind: 'TEACHER', title: 'Перевод статьи', assigned: 5, submitted: 1, done: 17 }] } })
    renderScreen(<TasksPage />)
    expect(screen.getByRole('heading', { name: 'Задачи группам' })).toBeInTheDocument()
    expect(screen.getByText('Готово: 5 из 5')).toBeInTheDocument()
  })

  it('should_explain_there_are_no_tasks_when_role_is_curator', () => {
    role = 'CURATOR'
    renderScreen(<TasksPage />)
    expect(screen.getByText('Для вашей роли задач нет')).toBeInTheDocument()
  })
})
