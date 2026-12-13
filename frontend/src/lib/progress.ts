/**
 * Safe progress numbers for widgets.
 * The mockup showed «17 из 5» — done greater than total. The UI must never show that:
 * negative or missing values become 0, done is capped by total, percent is 0..100
 * and is recomputed from done/total when the server value disagrees.
 */
export type ProgressSummary = { done: number; total: number; percent: number }

export function progressSummary(input: { done?: number; total?: number } | undefined): ProgressSummary {
  const total = Math.max(0, Math.floor(input?.total ?? 0))
  const done = Math.min(total, Math.max(0, Math.floor(input?.done ?? 0)))
  const percent = total === 0 ? 0 : Math.round((done / total) * 100)
  return { done, total, percent }
}

/** Percent from a backend number (may be null or out of range) clamped to 0..100. */
export function clampPercent(value: number | undefined | null): number {
  if (value === undefined || value === null || Number.isNaN(value)) return 0
  return Math.min(100, Math.max(0, Math.round(value)))
}
