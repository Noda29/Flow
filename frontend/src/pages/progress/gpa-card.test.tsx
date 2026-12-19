import { fireEvent, screen } from '@testing-library/react'
import type { GpaResponse } from '@/api/generated/model'
import { queryResult, renderScreen } from '@/test/render'
import { GpaCard } from './gpa-card'

let gpa = queryResult<GpaResponse>({ isPending: true })
vi.mock('@/api/generated/grades/grades', () => ({ useMyGpa: () => gpa }))

describe('GpaCard', () => {
  it('should_show_the_gpa_and_every_course_when_something_is_graded', () => {
    gpa = queryResult({
      data: {
        gpa: 3.5,
        maxPoints: 4,
        courses: [
          { courseId: 1, subjectName: 'Базы данных', finalPercent: 92.4, points: 4 },
          { courseId: 2, subjectName: 'UX-UI', finalPercent: 85, points: 3 },
          { courseId: 3, subjectName: 'Английский' },
        ],
      },
    })
    renderScreen(<GpaCard />)

    expect(screen.getByLabelText('GPA 3.5 из 4.0')).toBeInTheDocument()
    expect(screen.getByText('92% → 4.0')).toBeInTheDocument()
    expect(screen.getByText('85% → 3.0')).toBeInTheDocument()
    expect(screen.getByText('нет оценок')).toBeInTheDocument()
  })

  it('should_say_there_are_no_grades_when_the_gpa_is_null', () => {
    gpa = queryResult({ data: { maxPoints: 4, courses: [{ courseId: 3, subjectName: 'Английский' }] } })
    renderScreen(<GpaCard />)

    expect(screen.getByText('Оценок пока нет')).toBeInTheDocument()
  })

  it('should_offer_a_retry_when_loading_fails', () => {
    gpa = queryResult<GpaResponse>({ isError: true })
    renderScreen(<GpaCard />)

    fireEvent.click(screen.getByRole('button', { name: 'Повторить' }))
    expect(gpa.refetch).toHaveBeenCalled()
  })
})
