import { screen, within } from '@testing-library/react'
import type {
  CourseProgressResponse,
  PageResponseFeedPostResponse,
  PageResponseStudentTaskResponse,
} from '@/api/generated/model'
import type { Role } from '@/auth/roles'
import { queryResult, renderScreen } from '@/test/render'
import { PortfolioPage } from './portfolio-page'

let role: Role = 'STUDENT'
vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ role, user: { id: 12, fullName: 'Кенешбекова Бегайым' } }) }))

let courses = queryResult<CourseProgressResponse[]>({ isPending: true })
let tasks = queryResult<PageResponseStudentTaskResponse>({ isPending: true })
let feed = queryResult<PageResponseFeedPostResponse>({ isPending: true })
const useMy = vi.fn((_params?: unknown) => tasks)
vi.mock('@/api/generated/progress/progress', () => ({ useCourses: () => courses }))
vi.mock('@/api/generated/tasks/tasks', () => ({ useMy: (params: unknown) => useMy(params) }))
vi.mock('@/api/generated/feed/feed', () => ({ useFeed: () => feed }))

describe('PortfolioPage', () => {
  beforeEach(() => {
    role = 'STUDENT'
  })

  it('should_show_skeletons_when_data_is_loading', () => {
    courses = queryResult({ isPending: true })
    tasks = queryResult({ isPending: true })
    feed = queryResult({ isPending: true })
    renderScreen(<PortfolioPage />)
    expect(screen.getAllByRole('status', { name: 'Загрузка' })).toHaveLength(3)
  })

  it('should_show_retry_when_a_request_failed', () => {
    courses = queryResult({ isError: true })
    tasks = queryResult({ data: { items: [] } })
    feed = queryResult({ data: { items: [] } })
    renderScreen(<PortfolioPage />)
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_show_empty_sections_when_student_has_no_results_yet', () => {
    courses = queryResult({ data: [] })
    tasks = queryResult({ data: { items: [] } })
    feed = queryResult({ data: { items: [] } })
    renderScreen(<PortfolioPage />)
    expect(screen.getByText('Оценок пока нет')).toBeInTheDocument()
    expect(screen.getByText('Сданных работ пока нет')).toBeInTheDocument()
    expect(screen.getByText('Публикаций пока нет')).toBeInTheDocument()
  })

  it('should_assemble_best_results_works_and_own_posts_when_data_is_loaded', () => {
    courses = queryResult({
      data: [
        { courseId: 1, subjectName: 'Базы данных', done: 4, total: 5, myScorePercent: 92 },
        { courseId: 2, subjectName: 'ООП', done: 3, total: 5, myScorePercent: 78 },
      ],
    })
    tasks = queryResult({
      data: {
        items: [
          { taskId: 1, kind: 'GROUP', status: 'DONE', title: 'Проект FLOW', score: 10, maxScore: 10, subjectName: 'ООП' },
          { taskId: 2, kind: 'PERSONAL', status: 'DONE', title: 'Купить тетрадь' },
        ],
      },
    })
    feed = queryResult({
      data: {
        items: [
          { id: 1, authorId: 12, body: 'Показали FLOW на хакатоне', createdAt: '2026-12-10T10:00:00Z', likes: 5 },
          { id: 2, authorId: 7, body: 'Чужой пост', createdAt: '2026-12-11T10:00:00Z' },
        ],
      },
    })
    renderScreen(<PortfolioPage />)

    expect(useMy).toHaveBeenCalledWith(expect.objectContaining({ done: true }))
    const best = screen.getByRole('heading', { name: 'Лучшие результаты' }).parentElement!.parentElement!
    expect(within(best).getByText('Базы данных')).toBeInTheDocument()
    expect(within(best).getByText('92%')).toBeInTheDocument()
    expect(screen.getByText('85%')).toBeInTheDocument() // average of 92 and 78
    expect(screen.getByText('Проект FLOW')).toBeInTheDocument()
    expect(screen.getByText('Групповой проект')).toBeInTheDocument()
    expect(screen.queryByText('Купить тетрадь')).not.toBeInTheDocument()
    expect(screen.getByText('Показали FLOW на хакатоне')).toBeInTheDocument()
    expect(screen.queryByText('Чужой пост')).not.toBeInTheDocument()
  })

  it('should_show_only_posts_and_a_hint_when_user_is_teacher', () => {
    role = 'TEACHER'
    feed = queryResult({ data: { items: [{ id: 1, authorId: 12, body: 'Новость кафедры' }] } })
    renderScreen(<PortfolioPage />)
    expect(screen.getByText('Портфолио собирается для студентов')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Лучшие результаты' })).not.toBeInTheDocument()
    expect(screen.getByText('Новость кафедры')).toBeInTheDocument()
  })
})
