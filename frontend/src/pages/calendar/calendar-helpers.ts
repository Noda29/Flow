import type { CalendarItemResponse } from '@/api/generated/model'
import { toIsoDate, type Tone } from '@/lib/format'

/** Item kind → badge colour from docs/design/design-system.md: пара — фиолетовый, дедлайн — красный, событие колледжа — зелёный. */
export function itemTone(item: CalendarItemResponse): Tone {
  if (item.itemType === 'TASK_DEADLINE') return 'red'
  if (item.itemType === 'EVENT' && item.subtype === 'COLLEGE') return 'green'
  return 'violet'
}

/** First and last day of the month that contains `date`, as yyyy-mm-dd (GET /api/calendar needs both, up to 62 days). */
export function monthRange(date: Date): { from: string; to: string } {
  return {
    from: toIsoDate(new Date(date.getFullYear(), date.getMonth(), 1)),
    to: toIsoDate(new Date(date.getFullYear(), date.getMonth() + 1, 0)),
  }
}

/** Items grouped by local calendar day, days in order. */
export function groupByDay(items: CalendarItemResponse[]): [string, CalendarItemResponse[]][] {
  const days = new Map<string, CalendarItemResponse[]>()
  for (const item of [...items].sort((a, b) => (a.startsAt ?? '').localeCompare(b.startsAt ?? ''))) {
    if (!item.startsAt) continue
    const day = toIsoDate(new Date(item.startsAt))
    days.set(day, [...(days.get(day) ?? []), item])
  }
  return [...days.entries()].sort(([a], [b]) => a.localeCompare(b))
}
