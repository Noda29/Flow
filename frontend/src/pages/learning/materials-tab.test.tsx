import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import type { CourseResponse, MaterialResponse } from '@/api/generated/model'
import { MaterialsTab } from './materials-tab'

const courses: CourseResponse[] = [
  { id: 1, subjectName: 'Английский язык', groupCode: 'D-23-2', teacherId: 10 },
  { id: 2, subjectName: 'Типографика', groupCode: 'D-23-2', teacherId: 11 },
]
let materials: MaterialResponse[] = []
let userId = 99

vi.mock('@/api/generated/schedule/schedule', () => ({
  useMyCourses: () => ({ data: courses, isPending: false, isError: false, refetch: vi.fn() }),
}))
vi.mock('@/api/generated/course-materials/course-materials', () => ({
  useCourseMaterials: () => ({ data: materials, isPending: false, isError: false, refetch: vi.fn() }),
  useCreateCourseMaterial: () => ({ mutate: vi.fn(), isPending: false, isError: false }),
  useDeleteCourseMaterial: () => ({ mutate: vi.fn(), isPending: false }),
  getCourseMaterialsQueryKey: (id: number) => [`/api/courses/${id}/materials`],
}))
vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ user: { id: userId } }) }))

const renderTab = () =>
  render(
    <QueryClientProvider client={new QueryClient()}>
      <MaterialsTab />
    </QueryClientProvider>,
  )

describe('MaterialsTab', () => {
  it('should_show_read_only_list_when_user_is_a_student', () => {
    userId = 99
    materials = [{ id: 5, title: 'Лекция 1', kind: 'FILE', url: 'https://example.com/1.pdf', author: 'Шамилова Аяна' }]
    renderTab()
    expect(screen.getByRole('tab', { name: 'Английский язык', selected: true })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Лекция 1/ })).toHaveAttribute('href', 'https://example.com/1.pdf')
    expect(screen.queryByRole('form', { name: 'Новый материал' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Удалить/ })).not.toBeInTheDocument()
    // all courses are in one group, so the group code is not repeated on every chip
    expect(screen.queryByText(/D-23-2/)).not.toBeInTheDocument()
  })

  it('should_show_add_form_and_delete_when_user_teaches_the_course', () => {
    userId = 10
    materials = [{ id: 5, title: 'Лекция 1', kind: 'LINK', url: 'https://example.com' }]
    renderTab()
    expect(screen.getByRole('form', { name: 'Новый материал' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Удалить «Лекция 1»' })).toBeInTheDocument()
  })

  it('should_show_empty_state_when_course_has_no_materials', () => {
    userId = 99
    materials = []
    renderTab()
    expect(screen.getByText('Материалов пока нет')).toBeInTheDocument()
  })
})
