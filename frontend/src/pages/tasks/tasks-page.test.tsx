import { fireEvent, screen } from '@testing-library/react'
import type { PageResponseAuthoredTaskResponse, PageResponseStudentTaskResponse, TaskDetailsResponse } from '@/api/generated/model'
import { mutationResult, queryResult, renderScreen } from '@/test/render'
import { TasksPage } from './tasks-page'

let role = 'STUDENT'
vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ role }) }))

let my = queryResult<PageResponseStudentTaskResponse>({ isPending: true })
let authored = queryResult<PageResponseAuthoredTaskResponse>({ isPending: true })
let details = queryResult<TaskDetailsResponse>({ isPending: true })
const useMy = vi.fn((_params?: unknown) => my)
const advance = mutationResult()
const createGroup = mutationResult()
const createTeacher = mutationResult()
vi.mock('@/api/generated/tasks/tasks', () => ({
  useMy: (params: unknown) => useMy(params),
  useAuthored: () => authored,
  useAdvance: () => advance,
  useCreatePersonal: () => mutationResult(),
  useCreateTeacherTask: () => createTeacher,
  useCreateGroupTask: () => createGroup,
  useDetails: () => details,
  useAccept: () => mutationResult(),
  useSendBack: () => mutationResult(),
  useScore: () => mutationResult(),
  getMyQueryKey: () => ['/api/tasks/my'],
  getAuthoredQueryKey: () => ['/api/tasks/authored'],
  getDetailsQueryKey: (id: number) => [`/api/tasks/${id}`],
}))
vi.mock('@/api/generated/schedule/schedule', () => ({
  useMyCourses: () => queryResult({ data: [{ id: 4, subjectName: 'ООП', groupCode: 'D-23-2' }] }),
}))
vi.mock('@/api/generated/grades/grades', () => ({
  useGrades: () =>
    queryResult({ data: [{ student: { id: 11, fullName: 'Айгерим' } }, { student: { id: 12, fullName: 'Бакыт' } }, { student: { id: 13, fullName: 'Вика' } }] }),
}))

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

  it('should_send_link_and_comment_when_student_submits_for_review', () => {
    my = queryResult({ data: { items: [{ taskId: 1, kind: 'TEACHER', title: 'Лаба', status: 'IN_PROGRESS' }] } })
    renderScreen(<TasksPage />)
    fireEvent.click(screen.getByRole('button', { name: 'Сдать на проверку' }))
    expect(advance.mutate).not.toHaveBeenCalled()
    fireEvent.change(screen.getByLabelText(/Ссылка на работу/), { target: { value: ' https://github.com/anna/lab ' } })
    fireEvent.change(screen.getByLabelText('Комментарий для преподавателя'), { target: { value: 'Готово' } })
    fireEvent.click(screen.getByRole('button', { name: 'Сдать' }))
    expect(advance.mutate).toHaveBeenCalledWith({
      taskId: 1,
      data: { submissionLink: 'https://github.com/anna/lab', submissionComment: 'Готово' },
    })
  })

  it('should_block_submit_when_link_is_not_web_address', () => {
    my = queryResult({ data: { items: [{ taskId: 1, kind: 'TEACHER', title: 'Лаба', status: 'IN_PROGRESS' }] } })
    renderScreen(<TasksPage />)
    fireEvent.click(screen.getByRole('button', { name: 'Сдать на проверку' }))
    fireEvent.change(screen.getByLabelText(/Ссылка на работу/), { target: { value: 'javascript:alert(1)' } })
    expect(screen.getByText('Ссылка должна начинаться с https:// или http://')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Сдать' })).toBeDisabled()
  })

  it('should_submit_without_link_when_fields_are_empty', () => {
    my = queryResult({ data: { items: [{ taskId: 1, kind: 'TEACHER', title: 'Лаба', status: 'IN_PROGRESS' }] } })
    renderScreen(<TasksPage />)
    fireEvent.click(screen.getByRole('button', { name: 'Сдать на проверку' }))
    fireEvent.click(screen.getByRole('button', { name: 'Сдать' }))
    expect(advance.mutate).toHaveBeenCalledWith({ taskId: 1, data: { submissionLink: undefined, submissionComment: undefined } })
  })

  it('should_show_submitted_link_and_comment_when_teacher_opens_task', () => {
    role = 'TEACHER'
    authored = queryResult({ data: { items: [{ taskId: 7, kind: 'TEACHER', title: 'Эссе', assigned: 2, submitted: 1, done: 0 }] } })
    details = queryResult({
      data: {
        taskId: 7,
        maxScore: 10,
        assignments: [
          {
            student: { id: 11, fullName: 'Айгерим' },
            status: 'SUBMITTED',
            submissionLink: 'https://github.com/aigerim/essay',
            submissionComment: 'Проверьте вывод',
          },
          { student: { id: 12, fullName: 'Бакыт' }, status: 'SUBMITTED', submissionLink: 'javascript:alert(1)' },
        ],
      },
    })
    renderScreen(<TasksPage />)
    fireEvent.click(screen.getByText('Эссе'))
    const link = screen.getByRole('link', { name: /github\.com\/aigerim/ })
    expect(link).toHaveAttribute('href', 'https://github.com/aigerim/essay')
    expect(link).toHaveAttribute('rel', 'noopener noreferrer')
    expect(screen.getByText('«Проверьте вывод»')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: /javascript/ })).not.toBeInTheDocument()
  })

  it('should_mark_only_open_work_with_passed_deadline_as_overdue', () => {
    my = queryResult({
      data: {
        items: [
          { taskId: 1, kind: 'TEACHER', title: 'Лаба', status: 'IN_PROGRESS', deadline: '2020-01-10T10:00:00Z' },
          { taskId: 2, kind: 'TEACHER', title: 'Эссе', status: 'SUBMITTED', deadline: '2020-01-10T10:00:00Z' },
          { taskId: 3, kind: 'PERSONAL', title: 'План', status: 'TODO', deadline: '2999-01-10T10:00:00Z' },
        ],
      },
    })
    renderScreen(<TasksPage />)
    const overdue = screen.getAllByText('Просрочено')
    expect(overdue).toHaveLength(1)
    expect(overdue[0].closest('li')).toHaveTextContent('Лаба')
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

  it('should_require_two_students_and_send_ids_when_teacher_creates_group_task', () => {
    role = 'TEACHER'
    authored = queryResult({ data: { items: [] } })
    renderScreen(<TasksPage />)
    fireEvent.click(screen.getByRole('button', { name: /Новая задача/ }))
    fireEvent.change(screen.getByLabelText('Вид задачи'), { target: { value: 'group' } })
    fireEvent.change(screen.getByLabelText('Курс'), { target: { value: '4' } })
    fireEvent.change(screen.getByLabelText('Название'), { target: { value: 'Лендинг' } })
    fireEvent.change(screen.getByLabelText('Срок'), { target: { value: '2030-01-01T10:00' } })
    fireEvent.click(screen.getByLabelText('Айгерим'))
    expect(screen.getByRole('button', { name: 'Создать' })).toBeDisabled() // a team needs 2+
    fireEvent.click(screen.getByLabelText('Вика'))
    fireEvent.click(screen.getByRole('button', { name: 'Создать' }))
    expect(createGroup.mutate).toHaveBeenCalledWith({
      data: expect.objectContaining({ title: 'Лендинг', courseId: 4, studentIds: [11, 13] }),
    })
    expect(createTeacher.mutate).not.toHaveBeenCalled()
  })
})
