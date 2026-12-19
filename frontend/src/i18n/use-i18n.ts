import { createContext, useContext } from 'react'
import { LANGUAGES, MESSAGES, type Language, type MessageKey } from './messages'

export const STORAGE_KEY = 'flow.lang'

export type Translate = (key: MessageKey, vars?: Record<string, string | number>) => string
export type I18n = { lang: Language; setLang: (lang: Language) => void; t: Translate }

/** Text of [key] in [lang]: placeholders filled, plural form picked by the count {n}. */
export function translate(lang: Language, key: MessageKey, vars: Record<string, string | number> = {}): string {
  const message = MESSAGES[lang][key] ?? MESSAGES.ru[key]
  const template =
    typeof message === 'string'
      ? message
      : (message[new Intl.PluralRules(lang).select(Number(vars.n ?? 0))] ?? message.other)
  return template.replace(/\{(\w+)\}/g, (all, name: string) => (name in vars ? String(vars[name]) : all))
}

/** Language saved by the switcher, Russian by default. */
export function storedLanguage(): Language {
  try {
    const value = localStorage.getItem(STORAGE_KEY)
    return LANGUAGES.find((l) => l === value) ?? 'ru'
  } catch {
    return 'ru'
  }
}

// Default value is Russian, so components rendered without the provider (unit tests) still work.
export const I18nContext = createContext<I18n>({
  lang: 'ru',
  setLang: () => {},
  t: (key, vars) => translate('ru', key, vars),
})

export function useI18n(): I18n {
  return useContext(I18nContext)
}
