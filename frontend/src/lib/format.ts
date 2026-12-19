/**
 * Date/label helpers. The backend sends ISO instants; we show them in the user's local time and in the
 * language chosen in the top bar (currentLang()). Components that render these labels call useI18n(),
 * so they re-render when the language changes.
 */
import { LOCALES, type MessageKey } from '@/i18n/messages'
import { currentLang, tr } from '@/i18n/use-i18n'

const formatters = new Map<string, Intl.DateTimeFormat>()

/** Intl.DateTimeFormat of the current language, created once per language and option set. */
function dateFormat(name: string, options: Intl.DateTimeFormatOptions): Intl.DateTimeFormat {
  const locale = LOCALES[currentLang()]
  const id = `${locale}|${name}`
  let format = formatters.get(id)
  if (!format) {
    format = new Intl.DateTimeFormat(locale, options)
    formatters.set(id, format)
  }
  return format
}

const WEEKDAY_LONG_KEYS = [
  'weekdayLong.mon',
  'weekdayLong.tue',
  'weekdayLong.wed',
  'weekdayLong.thu',
  'weekdayLong.fri',
  'weekdayLong.sat',
  'weekdayLong.sun',
] as const

const pad2 = (n: number) => String(n).padStart(2, '0')

/**
 * Kyrgyz dates from the dictionary: browsers (Chrome among them) have no `ky` data in Intl and silently fall
 * back to Russian («воскресенье, 20 декабря»). Kyrgyz writes the day with a hyphen before the month: «20-декабрь».
 */
function formatKyrgyz(date: Date, options: Intl.DateTimeFormatOptions): string {
  const month = date.getMonth() + 1
  const monthName =
    options.month === 'short' ? tr(`monthShort.${month}` as MessageKey) : tr(`month.${month}` as MessageKey)
  let text = ''
  if (options.day && options.month) text = `${date.getDate()}-${monthName}`
  else if (options.month) text = monthName
  else if (options.day) text = String(date.getDate())
  if (options.year) text = text ? `${date.getFullYear()}-ж. ${text}` : String(date.getFullYear())
  if (options.weekday) {
    const weekday = tr(WEEKDAY_LONG_KEYS[(date.getDay() + 6) % 7])
    const shown = options.weekday === 'long' ? weekday : tr(WEEKDAY_KEYS[(date.getDay() + 6) % 7])
    text = text ? `${text}, ${shown}` : shown
  }
  if (options.hour !== undefined) {
    const clock = `${pad2(date.getHours())}:${pad2(date.getMinutes())}`
    text = text ? `${text}, ${clock}` : clock
  }
  return text
}

/** Date in the current language: Intl for Russian and English, the dictionary for Kyrgyz. */
function format(date: Date, options: Intl.DateTimeFormatOptions): string {
  if (currentLang() === 'ky') return formatKyrgyz(date, options)
  return dateFormat(JSON.stringify(options), options).format(date)
}

const TIME: Intl.DateTimeFormatOptions = { hour: '2-digit', minute: '2-digit' }
const DAY_MONTH: Intl.DateTimeFormatOptions = { day: 'numeric', month: 'long' }
const DAY_MONTH_WEEKDAY: Intl.DateTimeFormatOptions = { day: 'numeric', month: 'long', weekday: 'long' }

/** «12 дек., 14:30» / «Dec 12, 2:30 PM» / «12-дек., 14:30»: notifications and messages. */
export function formatDateTime(iso: string | undefined): string {
  return iso ? format(new Date(iso), { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }) : ''
}

/** Any other date format in the current language (charts, headers). */
export function formatDate(date: Date, options: Intl.DateTimeFormatOptions): string {
  return format(date, options)
}

/**
 * Object whose properties are translated when read: `LABELS[code]` stays a plain lookup for the
 * callers, but follows the language. Unknown codes give undefined, so `LABELS[x] ?? x` still works.
 */
function translatedLabels(keys: Record<string, MessageKey>): Record<string, string> {
  const labels: Record<string, string> = {}
  for (const [code, key] of Object.entries(keys)) {
    Object.defineProperty(labels, code, { get: () => tr(key), enumerable: true })
  }
  return labels
}

export function formatTime(iso: string | undefined): string {
  return iso ? format(new Date(iso), TIME) : ''
}

/** «10:00 – 11:30» */
export function formatTimeRange(startsAt: string | undefined, endsAt: string | undefined): string {
  return [formatTime(startsAt), formatTime(endsAt)].filter(Boolean).join(' – ')
}

/** «30 апреля» */
export function formatDayMonth(iso: string | undefined): string {
  return iso ? format(new Date(iso), DAY_MONTH) : ''
}

/** «20 мая, вторник» / «Tuesday, May 20» / «20-май, шейшемби» */
export function formatLongDate(date: Date): string {
  if (currentLang() !== 'ru') return format(date, DAY_MONTH_WEEKDAY)
  const parts = dateFormat('dayMonthWeekday', DAY_MONTH_WEEKDAY).formatToParts(date)
  const get = (type: Intl.DateTimeFormatPartTypes) => parts.find((p) => p.type === type)?.value ?? ''
  return `${get('day')} ${get('month')}, ${get('weekday')}`
}

/** Monday-first short weekday names: Пн–Вс / Mon–Sun / Дш–Жш (Intl has no such short Kyrgyz form). */
const WEEKDAY_KEYS = ['weekday.mon', 'weekday.tue', 'weekday.wed', 'weekday.thu', 'weekday.fri', 'weekday.sat', 'weekday.sun'] as const

/** «Пн» for a yyyy-mm-dd date (parsed as a local calendar day, not UTC midnight). */
export function formatShortWeekday(isoDate: string): string {
  return shortWeekdayOf(parseLocalDate(isoDate))
}

export function shortWeekdayOf(date: Date): string {
  return tr(WEEKDAY_KEYS[(date.getDay() + 6) % 7])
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
    ? `${monday.getDate()} – ${format(sunday, DAY_MONTH)}`
    : `${format(monday, DAY_MONTH)} – ${format(sunday, DAY_MONTH)}`
}

export function addDays(date: Date, days: number): Date {
  const next = new Date(date)
  next.setDate(next.getDate() + days)
  return next
}

const LESSON_TYPE_KEYS: Record<string, MessageKey> = {
  LECTURE: 'lessonType.LECTURE',
  PRACTICE: 'lessonType.PRACTICE',
  LAB_WORK: 'lessonType.LAB_WORK',
  EXAM: 'lessonType.EXAM',
}

export const LESSON_TYPE_LABELS: Record<string, string> = translatedLabels(LESSON_TYPE_KEYS)

export type Tone = 'violet' | 'orange' | 'green' | 'red' | 'gray'

export const LESSON_TYPE_TONES: Record<string, Tone> = {
  LECTURE: 'violet',
  PRACTICE: 'orange',
  LAB_WORK: 'green',
  EXAM: 'red',
}

/** `{ label, tone }` whose label is translated when read. */
function status(key: MessageKey, tone: Tone): { label: string; tone: Tone } {
  return {
    get label() {
      return tr(key)
    },
    tone,
  }
}

export const TASK_STATUS: Record<string, { label: string; tone: Tone }> = {
  TODO: status('taskStatus.TODO', 'gray'),
  IN_PROGRESS: status('taskStatus.IN_PROGRESS', 'violet'),
  SUBMITTED: status('taskStatus.SUBMITTED', 'orange'),
  DONE: status('taskStatus.DONE', 'green'),
}

/** Attendance marks (`AttendanceStatus` on the backend), in the order a teacher picks them. */
export const ATTENDANCE_STATUS: Record<string, { label: string; tone: Tone }> = {
  PRESENT: status('attendance.PRESENT', 'green'),
  LATE: status('attendance.LATE', 'orange'),
  EXCUSED: status('attendance.EXCUSED', 'violet'),
  ABSENT: status('attendance.ABSENT', 'red'),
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

/** Calendar item subtypes from v_calendar_items. Unknown values are shown as is. */
export const EVENT_SUBTYPE_LABELS: Record<string, string> = translatedLabels({
  ...LESSON_TYPE_KEYS,
  PERSONAL: 'eventType.PERSONAL',
  TEACHER: 'eventType.TEACHER',
  GROUP: 'eventType.GROUP',
  COLLEGE: 'eventType.COLLEGE',
})

const CURRENCY_LABELS: Record<string, string> = translatedLabels({ KGS: 'currency.KGS' })

/** "38 500 сом": whole amounts without ",00"; unknown currency codes are shown as is. */
export function formatMoney(amount: number | undefined, currency = 'KGS'): string {
  const number = new Intl.NumberFormat(LOCALES[currentLang()], { maximumFractionDigits: 2 }).format(amount ?? 0)
  return `${number} ${CURRENCY_LABELS[currency] ?? currency}`
}
