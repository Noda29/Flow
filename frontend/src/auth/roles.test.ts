import { canAccess, toRole } from './roles'

describe('roles', () => {
  it('should_parse_known_role_when_backend_sends_it', () => {
    expect(toRole('TEACHER')).toBe('TEACHER')
    expect(toRole('HACKER')).toBeUndefined()
    expect(toRole(undefined)).toBeUndefined()
  })

  it('should_show_progress_and_payment_only_to_students', () => {
    expect(canAccess('STUDENT', 'progress')).toBe(true)
    expect(canAccess('TEACHER', 'progress')).toBe(false)
    expect(canAccess('CURATOR', 'payment')).toBe(false)
  })

  it('should_show_grades_to_curator_and_teacher_when_they_see_the_group', () => {
    expect(canAccess('CURATOR', 'grades')).toBe(true)
    expect(canAccess('TEACHER', 'grades')).toBe(true)
  })

  it('should_hide_learning_from_admin_when_admin_has_no_timetable', () => {
    expect(canAccess('ADMIN', 'learning')).toBe(false)
    expect(canAccess('CURATOR', 'learning')).toBe(true)
    expect(canAccess(undefined, 'learning')).toBe(false)
  })
})
