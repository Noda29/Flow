import { clampPercent, progressSummary } from './progress'

describe('progressSummary', () => {
  it('should_cap_done_by_total_when_server_sends_17_of_5', () => {
    expect(progressSummary({ done: 17, total: 5 })).toEqual({ done: 5, total: 5, percent: 100 })
  })

  it('should_return_zero_percent_when_there_are_no_tasks', () => {
    expect(progressSummary({ done: 0, total: 0 })).toEqual({ done: 0, total: 0, percent: 0 })
  })

  it('should_treat_missing_and_negative_values_as_zero_when_data_is_incomplete', () => {
    expect(progressSummary(undefined)).toEqual({ done: 0, total: 0, percent: 0 })
    expect(progressSummary({ done: -3, total: 4 })).toEqual({ done: 0, total: 4, percent: 0 })
  })

  it('should_round_percent_when_division_is_not_exact', () => {
    expect(progressSummary({ done: 1, total: 3 }).percent).toBe(33)
  })
})

describe('clampPercent', () => {
  it('should_keep_value_inside_0_100_when_input_is_out_of_range', () => {
    expect(clampPercent(140)).toBe(100)
    expect(clampPercent(-5)).toBe(0)
    expect(clampPercent(null)).toBe(0)
    expect(clampPercent(72.6)).toBe(73)
  })
})
