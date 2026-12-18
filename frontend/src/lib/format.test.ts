import {
  attendanceTone,
  deadlineTone,
  formatMoney,
  formatPercent,
  formatWeekRange,
  isOverdue,
  toIsoDate,
} from './format'

describe('format', () => {
  it('should_show_monday_to_sunday_when_date_is_a_sunday', () => {
    expect(formatWeekRange(new Date(2026, 11, 13))).toBe('7 – 13 декабря')
  })

  it('should_name_both_months_when_week_crosses_month_border', () => {
    expect(formatWeekRange(new Date(2026, 11, 1))).toBe('30 ноября – 6 декабря')
  })

  it('should_format_local_date_for_query_params', () => {
    expect(toIsoDate(new Date(2026, 0, 5))).toBe('2026-01-05')
  })

  it('should_color_deadline_by_time_left', () => {
    const now = new Date('2026-12-13T12:00:00Z')
    expect(deadlineTone('2026-12-13T10:00:00Z', now)).toBe('red')
    expect(deadlineTone('2026-12-14T12:00:00Z', now)).toBe('orange')
    expect(deadlineTone('2026-12-20T12:00:00Z', now)).toBe('green')
  })
})

describe('isOverdue', () => {
  const now = new Date('2026-12-13T12:00:00Z')
  const past = '2026-12-13T10:00:00Z'

  it('should_be_overdue_when_deadline_passed_and_work_is_on_students_side', () => {
    expect(isOverdue(past, 'TODO', now)).toBe(true)
    expect(isOverdue(past, 'IN_PROGRESS', now)).toBe(true)
  })

  it('should_not_be_overdue_when_work_is_handed_in_done_or_deadline_ahead', () => {
    expect(isOverdue(past, 'SUBMITTED', now)).toBe(false)
    expect(isOverdue(past, 'DONE', now)).toBe(false)
    expect(isOverdue('2026-12-14T12:00:00Z', 'TODO', now)).toBe(false)
    expect(isOverdue(undefined, 'TODO', now)).toBe(false)
  })
})

describe('formatMoney', () => {
  it('should_print_som_without_zero_kopecks_when_currency_is_KGS', () => {
    expect(formatMoney(38500, 'KGS').replace(/\s/g, ' ')).toBe('38 500 сом')
  })
  it('should_keep_code_when_currency_is_unknown', () => {
    expect(formatMoney(12.5, 'USD')).toBe('12,5 USD')
  })
})

describe('attendance', () => {
  it('should_color_percent_by_thresholds_when_attendance_is_shown', () => {
    expect(attendanceTone(100)).toBe('green')
    expect(attendanceTone(80)).toBe('green')
    expect(attendanceTone(79)).toBe('orange')
    expect(attendanceTone(60)).toBe('orange')
    expect(attendanceTone(59)).toBe('red')
    expect(attendanceTone(0)).toBe('red')
    expect(attendanceTone(null)).toBe('gray')
  })

  it('should_show_dash_when_percent_is_unknown', () => {
    expect(formatPercent(75)).toBe('75%')
    expect(formatPercent(0)).toBe('0%')
    expect(formatPercent(null)).toBe('—')
    expect(formatPercent(undefined)).toBe('—')
  })
})
