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

  it('should_limit_assistant_and_task_views_when_role_has_no_assignments', () => {
    expect(canAccess('STUDENT', 'assistant')).toBe(true)
    expect(canAccess('TEACHER', 'assistant')).toBe(false)
    expect(canAccess('TEACHER', 'tasksAuthored')).toBe(true)
    expect(canAccess('CURATOR', 'tasksMy')).toBe(false)
  })

  it('should_open_risk_radar_only_to_curator_and_admin_when_checking_staff_views', () => {
    expect(canAccess('CURATOR', 'riskRadar')).toBe(true)
    expect(canAccess('ADMIN', 'riskRadar')).toBe(true)
    expect(canAccess('STUDENT', 'riskRadar')).toBe(false)
    expect(canAccess('TEACHER', 'riskRadar')).toBe(false)
  })
})
