import { academicYear, codePattern, CODE_SIZE, fnv1a, patternRows, studentIdNumber } from './student-id'

describe('student-id', () => {
  it('should_pad_user_id_to_five_digits_when_number_is_built', () => {
    expect(studentIdNumber(12)).toBe('FLOW-00012')
    expect(studentIdNumber(123456)).toBe('FLOW-123456')
    expect(studentIdNumber(-3)).toBe('FLOW-00000')
  })

  it('should_start_new_academic_year_in_september_when_year_is_built', () => {
    expect(academicYear(new Date(2026, 7, 31))).toBe('2025/2026')
    expect(academicYear(new Date(2026, 8, 1))).toBe('2026/2027')
    expect(academicYear(new Date(2027, 0, 15))).toBe('2026/2027')
  })

  it('should_draw_three_corner_squares_when_pattern_is_built', () => {
    const rows = patternRows(codePattern('FLOW-00012'))
    expect(rows).toHaveLength(CODE_SIZE)
    expect(rows.every((r) => r.length === CODE_SIZE)).toBe(true)
    expect(rows[0].startsWith('#######.')).toBe(true)
    expect(rows[0].endsWith('.#######')).toBe(true)
    expect(rows[3].startsWith('#.###.#.')).toBe(true)
    expect(rows[20].startsWith('#######.')).toBe(true)
  })

  // Golden values: mobile/test/features/profile/student_id_test.dart expects the same rows,
  // so the web card and the phone card show the same picture for one student.
  it('should_match_mobile_golden_when_seed_is_flow_00012', () => {
    expect(fnv1a('FLOW-00012')).toBe(648394091)
    const rows = patternRows(codePattern('FLOW-00012'))
    expect(rows[8]).toBe('##....##.#..###..#..#')
    expect(rows[14]).toBe('#######.####.###.#...')
  })

  it('should_give_same_pattern_only_for_same_seed_when_called_twice', () => {
    expect(codePattern('FLOW-00012')).toEqual(codePattern('FLOW-00012'))
    expect(codePattern('FLOW-00013')).not.toEqual(codePattern('FLOW-00012'))
  })
})
