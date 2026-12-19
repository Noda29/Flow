/**
 * UI dictionaries, one module per area in ./dict. Russian is the source: every area must have the
 * same keys in all languages (defineMessages checks it at compile time, i18n.test.tsx at run time).
 * Kyrgyz texts were written by the team; a native speaker should proofread them.
 */
import { LANGUAGES, type Language, type Message } from './types'
import { admin } from './dict/admin'
import { assistant } from './dict/assistant'
import { calendar } from './dict/calendar'
import { common } from './dict/common'
import { community } from './dict/community'
import { core } from './dict/core'
import { feed } from './dict/feed'
import { learning } from './dict/learning'
import { login } from './dict/login'
import { notes } from './dict/notes'
import { progress } from './dict/progress'
import { tasks } from './dict/tasks'

export { LANGUAGES, type Language, type Message, type Plural } from './types'

const AREAS = [core, common, progress, learning, tasks, notes, community, feed, calendar, assistant, admin, login]

// Listed one by one: inferring from the AREAS array would merge the areas into one type and lose the keys.
type KeysOf<A> = A extends Record<Language, Record<infer K, Message>> ? K : never
export type MessageKey =
  | KeysOf<typeof core>
  | KeysOf<typeof common>
  | KeysOf<typeof progress>
  | KeysOf<typeof learning>
  | KeysOf<typeof tasks>
  | KeysOf<typeof notes>
  | KeysOf<typeof community>
  | KeysOf<typeof feed>
  | KeysOf<typeof calendar>
  | KeysOf<typeof assistant>
  | KeysOf<typeof admin>
  | KeysOf<typeof login>
export type Messages = Record<MessageKey, Message>

function merge(lang: Language): Messages {
  return Object.assign({}, ...AREAS.map((area) => area[lang])) as Messages
}

export const MESSAGES: Record<Language, Messages> = Object.fromEntries(
  LANGUAGES.map((lang) => [lang, merge(lang)]),
) as Record<Language, Messages>

/** Short codes on the switcher. Kyrgyz is `ky` in ISO 639-1; people know it as KG. */
export const LANGUAGE_LABELS: Record<Language, { short: string; name: string }> = {
  ru: { short: 'RU', name: 'Русский' },
  en: { short: 'EN', name: 'English' },
  ky: { short: 'KG', name: 'Кыргызча' },
}

/** BCP 47 locale of each language for Intl (dates, numbers). */
export const LOCALES: Record<Language, string> = { ru: 'ru-RU', en: 'en-US', ky: 'ky-KG' }
