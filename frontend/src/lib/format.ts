/** Date/label helpers. The backend sends ISO instants; we show them in the user's local time. */

const time = new Intl.DateTimeFormat('ru-RU', { hour: '2-digit', minute: '2-digit' })
const dayMonth = new Intl.DateTimeFormat('ru-RU', { day: 'numeric', month: 'long' })
const dayMonthWeekday = new Intl.DateTimeFormat('ru-RU', { day: 'numeric', month: 'long', weekday: 'long' })
const shortWeekday = new Intl.DateTimeFormat('ru-RU', { weekday: 'short' })

export function formatTime(iso: string | undefined): string {
  return iso ? time.format(new Date(iso)) : ''
}

/** «10:00 – 11:30» */
export function formatTimeRange(startsAt: string | undefined, endsAt: string | undefined): string {
  return [formatTime(startsAt), formatTime(endsAt)].filter(Boolean).join(' – ')
}

/** «30 апреля» */
export function formatDayMonth(iso: string | undefined): string {
  return iso ? dayMonth.format(new Date(iso)) : ''
}

/** «20 мая, вторник» */
export function formatLongDate(date: Date): string {
  const parts = dayMonthWeekday.formatToParts(date)
  const get = (type: Intl.DateTimeFormatPartTypes) => parts.find((p) => p.type === type)?.value ?? ''
  return `${get('day')} ${get('month')}, ${get('weekday')}`
}

/** «Пн» for a yyyy-mm-dd date (parsed as a local calendar day, not UTC midnight). */
export function formatShortWeekday(isoDate: string): string {
  const w = shortWeekday.format(parseLocalDate(isoDate))
  return w.charAt(0).toUpperCase() + w.slice(1)
}

export function parseLocalDate(isoDate: string): Date {
  const [y, m, d] = isoDate.split('-').map(Number)
  return new Date(y, m - 1, d)
}

/** yyyy-mm-dd of a local date, for query parameters like ?date= */
export function toIsoDate(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

/** «7 – 13 декабря» for the Monday-based week that contains the date. */
export function formatWeekRange(date: Date): string {
  const monday = addDays(date, -((date.getDay() + 6) % 7))
  const sunday = addDays(monday, 6)
  const sameMonth = monday.getMonth() === sunday.getMonth()
  return sameMonth
    ? `${monday.getDate()} – ${dayMonth.format(sunday)}`
    : `${dayMonth.format(monday)} – ${dayMonth.format(sunday)}`
}

export function addDays(date: Date, days: number): Date {
  const next = new Date(date)
  next.setDate(next.getDate() + days)
  return next
}

export const LESSON_TYPE_LABELS: Record<string, string> = {
  LECTURE: 'Лекция',
  PRACTICE: 'Практика',
  LAB_WORK: 'Лабораторная',
  EXAM: 'Экзамен',
}

export type Tone = 'violet' | 'orange' | 'green' | 'red' | 'gray'

export const LESSON_TYPE_TONES: Record<string, Tone> = {
  LECTURE: 'violet',
  PRACTICE: 'orange',
  LAB_WORK: 'green',
  EXAM: 'red',
}

export const TASK_STATUS: Record<string, { label: string; tone: Tone }> = {
  TODO: { label: 'Не начато', tone: 'gray' },
  IN_PROGRESS: { label: 'В процессе', tone: 'violet' },
  SUBMITTED: { label: 'На проверке', tone: 'orange' },
  DONE: { label: 'Готово', tone: 'green' },
}

/** Attendance marks (`AttendanceStatus` on the backend), in the order a teacher picks them. */
export const ATTENDANCE_STATUS: Record<string, { label: string; tone: Tone }> = {
  PRESENT: { label: 'Присутствовал', tone: 'green' },
  LATE: { label: 'Опоздал', tone: 'orange' },
  EXCUSED: { label: 'Уважительная', tone: 'violet' },
  ABSENT: { label: 'Отсутствовал', tone: 'red' },
}

/** Attendance percentage colour: ≥ 80 green, 60–79 warning (yellow/orange), < 60 red, unknown gray. */
export function attendanceTone(percent: number | null | undefined): Tone {
  if (percent === null || percent === undefined) return 'gray'
  if (percent >= 80) return 'green'
  if (percent >= 60) return 'orange'
  return 'red'
}

/** «75%», or «—» while nothing countable is marked (`percent: null`). */
export function formatPercent(percent: number | null | undefined): string {
  return percent === null || percent === undefined ? '—' : `${percent}%`
}

/** Deadline badge colour: overdue → red, within 3 days → orange, else green. */
export function deadlineTone(iso: string | undefined, now = new Date()): Tone {
  if (!iso) return 'gray'
  const hoursLeft = (new Date(iso).getTime() - now.getTime()) / 3_600_000
  if (hoursLeft < 0) return 'red'
  if (hoursLeft < 72) return 'orange'
  return 'green'
}

/**
 * «Просрочено»: the deadline has passed and the work is still on the student's side (not started or in progress).
 * Handed-in (SUBMITTED) and finished work is never overdue for the student.
 */
export function isOverdue(deadline: string | undefined, status: string | undefined, now = new Date()): boolean {
  if (!deadline || (status !== 'TODO' && status !== 'IN_PROGRESS')) return false
  return new Date(deadline).getTime() < now.getTime()
}

/** Calendar item subtypes from v_calendar_items → Russian. Unknown values are shown as is. */
export const EVENT_SUBTYPE_LABELS: Record<string, string> = {
  ...LESSON_TYPE_LABELS,
  PERSONAL: 'Личная задача',
  TEACHER: 'От преподавателя',
  GROUP: 'Групповая задача',
  COLLEGE: 'Событие колледжа',
}

const CURRENCY_LABELS: Record<string, string> = { KGS: 'сом' }

/** "38 500 сом": whole amounts without ",00"; unknown currency codes are shown as is. */
export function formatMoney(amount: number | undefined, currency = 'KGS'): string {
  const number = new Intl.NumberFormat('ru-RU', { maximumFractionDigits: 2 }).format(amount ?? 0)
  return `${number} ${CURRENCY_LABELS[currency] ?? currency}`
}
