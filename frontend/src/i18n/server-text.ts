/**
 * The backend answers the assistant and the risk radar with ready Russian sentences (command replies, risk reasons,
 * radar factors). This module recognises every known sentence, pulls the numbers out of it and builds the text again
 * from the dictionary of the chosen language. An unknown or reworded sentence is returned unchanged, so a backend
 * change can never blank out or break the screen: it just stays in Russian until the matcher is updated.
 *
 * Sources of the templates (keep in sync): RiskReasonExplainer, StudentRiskSignals.factors(), MakePlanAction,
 * ShowRisksAction, RecalculateRisksAction.
 */
import { MESSAGES, type Language, type MessageKey } from './messages'
import { translate, type Vars } from './use-i18n'

type Matcher = { pattern: RegExp; key: MessageKey; vars: (m: RegExpMatchArray) => Vars }

const NOUN = (forms: string) => `(?:${forms})`
const num = (m: RegExpMatchArray, i = 1) => Number(m[i])

const REASONS: Matcher[] = [
  { pattern: /^Дедлайн уже прошёл$/, key: 'reason.deadlinePassed', vars: () => ({}) },
  { pattern: /^До дедлайна менее 24 ч$/, key: 'reason.under24h', vars: () => ({}) },
  { pattern: /^Задача ещё не взята в работу$/, key: 'reason.notStarted', vars: () => ({}) },
  { pattern: /^Возвращалась на доработку \((\d+)\)$/, key: 'reason.rework', vars: (m) => ({ n: num(m) }) },
  { pattern: /^Посещаемость (\d+)% за 30 дней$/, key: 'reason.attendance', vars: (m) => ({ n: num(m) }) },
  {
    pattern: new RegExp(`^(\\d+) ${NOUN('прогул|прогула|прогулов')} за 2 недели$`),
    key: 'reason.absences',
    vars: (m) => ({ n: num(m) }),
  },
  { pattern: /^Частые опоздания в прошлых работах$/, key: 'reason.oftenLate', vars: () => ({}) },
  { pattern: /^Низкий средний балл по курсу$/, key: 'reason.lowScore', vars: () => ({}) },
  {
    pattern: new RegExp(`^Высокая нагрузка: ещё (\\d+) ${NOUN('задача|задачи|задач')} рядом$`),
    key: 'reason.load',
    vars: (m) => ({ n: num(m) }),
  },
  {
    pattern: new RegExp(`^Плотное расписание: (\\d+) ${NOUN('пара|пары|пар')} до дедлайна$`),
    key: 'reason.schedule',
    vars: (m) => ({ n: num(m) }),
  },
]

const FACTORS: Matcher[] = [
  {
    pattern: new RegExp(`^(\\d+) ${NOUN('задача|задачи|задач')} с высоким риском$`),
    key: 'factor.highRiskTasks',
    vars: (m) => ({ n: num(m) }),
  },
  { pattern: /^Риск срыва дедлайна (\d+)%$/, key: 'factor.deadlineRisk', vars: (m) => ({ n: num(m) }) },
  { pattern: /^Посещаемость (\d+)%$/, key: 'factor.attendance', vars: (m) => ({ n: num(m) }) },
  // Amount is grouped by spaces and uses a comma: «30 000», «1 250,5»; the currency code is shown as is.
  { pattern: /^Долг (\d[\d ]*(?:,\d+)?) (\S+)$/, key: 'factor.debt', vars: (m) => ({ amount: m[1], currency: m[2] }) },
]

const REPLIES: Matcher[] = [
  { pattern: /^Оценка обновлена, задач: (\d+)$/, key: 'reply.recalculated', vars: (m) => ({ n: num(m) }) },
  { pattern: /^Открытых задач с дедлайном нет, рисковать нечем$/, key: 'reply.noRisks', vars: () => ({}) },
  {
    pattern: /^Задач с высоким риском: (\d+) из (\d+)$/,
    key: 'reply.highRisks',
    vars: (m) => ({ high: num(m), total: num(m, 2) }),
  },
  { pattern: /^Открытых задач с дедлайном нет, план пуст$/, key: 'reply.planEmpty', vars: () => ({}) },
  {
    pattern: /^План на (\d+) дн\.: задач (\d+), не поместилось (\d+)$/,
    key: 'reply.planUnfit',
    vars: (m) => ({ days: num(m), planned: num(m, 2), unplanned: num(m, 3) }),
  },
  {
    pattern: /^План на (\d+) дн\.: задач (\d+)$/,
    key: 'reply.plan',
    vars: (m) => ({ days: num(m), planned: num(m, 2) }),
  },
  { pattern: /^Срок: (.+)$/, key: 'reply.due', vars: (m) => ({ date: m[1] }) },
  { pattern: /^не поместилось в план$/, key: 'reply.notFit', vars: () => ({}) },
]

const WEEKDAYS = ['пн', 'вт', 'ср', 'чт', 'пт', 'сб', 'вс']
const PLAN_DAY = /^(\d{2}\.\d{2}), (пн|вт|ср|чт|пт|сб|вс)( · впритык к сроку или позже)?$/

function apply(matchers: Matcher[], text: string, lang: Language): string {
  for (const { pattern, key, vars } of matchers) {
    const match = text.match(pattern)
    if (match) return translate(lang, key, vars(match))
  }
  return text
}

const WEEKDAY_KEYS: MessageKey[] = [
  'weekday.mon',
  'weekday.tue',
  'weekday.wed',
  'weekday.thu',
  'weekday.fri',
  'weekday.sat',
  'weekday.sun',
]

/**
 * Short weekday of Monday + index in the language: «пн» → «Mon» / «Дш». Taken from the dictionary, not from
 * `Intl.DateTimeFormat`: browsers without Kyrgyz ICU data (Chrome) fall back to Russian there. Russian keeps the
 * server text as it is.
 */
function weekday(index: number, serverText: string, lang: Language): string {
  return lang === 'ru' ? serverText : translate(lang, WEEKDAY_KEYS[index])
}

/** A reason of a task risk («До дедлайна менее 24 ч»). Unknown text stays as the server sent it. */
export function localizeReason(text: string, lang: Language): string {
  return apply(REASONS, text, lang)
}

/** A factor of the radar card («Посещаемость 60%», «Долг 30 000 KGS»). Unknown text stays as is. */
export function localizeFactor(text: string, lang: Language): string {
  return apply(FACTORS, text, lang)
}

/** A message or an item line of an assistant reply («Оценка обновлена, задач: 3»; plan day «21.12, пн»). */
export function localizeReply(text: string, lang: Language): string {
  const day = text.match(PLAN_DAY)
  if (day) {
    const label = `${day[1]}, ${weekday(WEEKDAYS.indexOf(day[2]), day[2], lang)}`
    return day[3] ? translate(lang, 'reply.tight', { day: label }) : label
  }
  return apply(REPLIES, text, lang)
}

/** Title or description of an assistant command by its code; the server text when the code is unknown. */
export function localizeCommand(id: string | undefined, part: 'title' | 'description', fallback: string, lang: Language): string {
  const key = `cmd.${id}.${part}`
  return key in MESSAGES.ru ? translate(lang, key as MessageKey) : fallback
}
