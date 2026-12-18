import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen, within } from '@testing-library/react'
import type {
  CourseAttendanceResponse,
  CourseResponse,
  LessonAttendanceResponse,
  MyAttendanceResponse,
} from '@/api/generated/model'
import { AttendanceTab } from './attendance-tab'

const my: MyAttendanceResponse = {
  overall: { total: 5, present: 3, late: 1, excused: 0, absent: 1, percent: 80 },
  courses: [
    {
      courseId: 1,
      subjectName: 'Базы данных',
      teacherName: 'Айдар Асакеев',
      summary: { total: 3, present: 2, absent: 1, percent: 67 },
    },
    { courseId: 2, subjectName: 'Английский язык', summary: { total: 2, present: 1, late: 1, percent: 50 } },
    { courseId: 3, subjectName: 'Математический анализ', summary: { total: 0, percent: null } },
  ],
  history: [
    {
      lessonId: 11,
      courseId: 2,
      subjectName: 'Английский язык',
      type: 'PRACTICE',
      startsAt: '2026-12-15T04:40:00Z',
      status: 'LATE',
      note: 'Опоздание на 15 минут',
    },
    { lessonId: 10, courseId: 1, subjectName: 'Базы данных', type: 'LECTURE', startsAt: '2026-12-14T03:00:00Z', status: 'ABSENT' },
  ],
}

const courses: CourseResponse[] = [{ id: 1, subjectName: 'Базы данных', groupCode: 'D-23-2', teacherId: 10 }]
const courseSheet: CourseAttendanceResponse = {
  courseId: 1,
  lessons: [{ lessonId: 10, type: 'LECTURE', startsAt: '2026-12-14T03:00:00Z', markedCount: 1 }],
  students: [
    { studentId: 1, fullName: 'Абдуллаева Бегаим', summary: { total: 1, late: 1, percent: 100 } },
    { studentId: 2, fullName: 'Асанов Тимур', summary: { total: 0, percent: null } },
  ],
}
const lessonSheet: LessonAttendanceResponse = {
  lessonId: 10,
  students: [
    { studentId: 1, fullName: 'Абдуллаева Бегаим', status: 'LATE', note: 'автобус' },
    { studentId: 2, fullName: 'Асанов Тимур' },
  ],
}

let role = 'STUDENT'
let userId = 1
let myQuery: { data?: MyAttendanceResponse; isPending: boolean; isError: boolean; refetch: () => void }
const mutate = vi.fn()

vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ role, user: { id: userId } }) }))
vi.mock('@/api/generated/schedule/schedule', () => ({
  useMyCourses: () => ({ data: courses, isPending: false, isError: false, refetch: vi.fn() }),
}))
vi.mock('@/api/generated/attendance/attendance', () => ({
  useMyAttendance: () => myQuery,
  useCourseAttendance: () => ({ data: courseSheet, isPending: false, isError: false, refetch: vi.fn() }),
  useLessonAttendance: () => ({ data: lessonSheet, isPending: false, isError: false, refetch: vi.fn() }),
  useMarkLessonAttendance: () => ({ mutate, isPending: false, isError: false, isSuccess: false }),
  getCourseAttendanceQueryKey: (id: number) => [`/api/courses/${id}/attendance`],
  getLessonAttendanceQueryKey: (id: number) => [`/api/lessons/${id}/attendance`],
}))

const renderTab = () =>
  render(
    <QueryClientProvider client={new QueryClient()}>
      <AttendanceTab />
    </QueryClientProvider>,
  )

beforeEach(() => {
  mutate.mockReset()
  myQuery = { data: my, isPending: false, isError: false, refetch: vi.fn() }
})

describe('AttendanceTab for a student', () => {
  beforeEach(() => {
    role = 'STUDENT'
    userId = 1
  })

  it('should_show_coloured_percent_per_course_when_attendance_is_loaded', () => {
    renderTab()
    expect(screen.getByText('80%')).toHaveClass('text-success')
    expect(screen.getByText('67%')).toHaveClass('text-accent-orange')
    expect(screen.getByText('50%')).toHaveClass('text-danger')
    // A course without marks has no percent yet, not 0 %.
    expect(screen.getByText('—')).toBeInTheDocument()
  })

  it('should_list_history_and_filter_it_by_course_and_status', () => {
    renderTab()
    const history = screen.getByRole('list', { name: 'История занятий' })
    expect(within(history).getAllByRole('listitem')).toHaveLength(2)
    expect(within(history).getByText('Опоздание на 15 минут')).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: /Английский язык/ }))
    expect(within(screen.getByRole('list', { name: 'История занятий' })).getAllByRole('listitem')).toHaveLength(1)

    fireEvent.change(screen.getByRole('combobox', { name: 'Статус' }), { target: { value: 'ABSENT' } })
    expect(screen.getByText('Нет занятий с такими отметками')).toBeInTheDocument()
  })

  it('should_show_empty_state_when_student_has_no_courses', () => {
    myQuery = { data: { overall: {}, courses: [], history: [] }, isPending: false, isError: false, refetch: vi.fn() }
    renderTab()
    expect(screen.getByText('Курсов пока нет')).toBeInTheDocument()
  })

  it('should_show_skeleton_and_error_states', () => {
    myQuery = { data: undefined, isPending: true, isError: false, refetch: vi.fn() }
    const { unmount } = renderTab()
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
    unmount()

    myQuery = { data: undefined, isPending: false, isError: true, refetch: vi.fn() }
    renderTab()
    expect(screen.getByRole('alert')).toHaveTextContent('Не удалось загрузить данные')
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })
})

describe('AttendanceTab for staff', () => {
  it('should_send_whole_sheet_with_kept_note_when_teacher_saves', () => {
    role = 'TEACHER'
    userId = 10
    renderTab()

    const save = screen.getByRole('button', { name: 'Сохранить' })
    expect(save).toBeDisabled()

    const timur = screen.getByRole('radiogroup', { name: 'Асанов Тимур' })
    fireEvent.click(within(timur).getByRole('radio', { name: 'Отсутствовал' }))
    expect(save).toBeEnabled()
    fireEvent.click(save)

    expect(mutate).toHaveBeenCalledWith({
      lessonId: 10,
      data: {
        marks: [
          { studentId: 1, status: 'LATE', note: 'автобус' },
          { studentId: 2, status: 'ABSENT', note: undefined },
        ],
      },
    })
  })

  it('should_mark_unmarked_students_present_when_all_present_is_pressed', () => {
    role = 'TEACHER'
    userId = 10
    renderTab()

    fireEvent.click(screen.getByRole('button', { name: /Все присутствуют/ }))
    fireEvent.click(screen.getByRole('button', { name: 'Сохранить' }))

    expect(mutate.mock.calls[0][0].data.marks.map((m: { status: string }) => m.status)).toEqual(['LATE', 'PRESENT'])
  })

  it('should_show_read_only_sheet_and_summary_when_user_is_curator', () => {
    role = 'CURATOR'
    userId = 30
    renderTab()

    expect(screen.queryByRole('button', { name: 'Сохранить' })).not.toBeInTheDocument()
    expect(screen.queryByRole('radiogroup')).not.toBeInTheDocument()
    expect(screen.getByText('Не отмечен')).toBeInTheDocument()
    expect(screen.getByRole('table')).toHaveTextContent('Асанов Тимур')
    expect(screen.getByText('100%')).toBeInTheDocument()
  })
})
