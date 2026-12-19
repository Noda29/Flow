import { createContext, useContext } from 'react'
import { LANGUAGES, MESSAGES, type Language, type MessageKey } from './messages'

export const STORAGE_KEY = 'flow.lang'

export type Vars = Record<string, string | number>
export type Translate = (key: MessageKey, vars?: Vars) => string
export type I18n = { lang: Language; setLang: (lang: Language) => void; t: Translate }

/** Text of [key] in [lang]: placeholders filled, plural form picked by the count {n}. */
export function translate(lang: Language, key: MessageKey, vars: Vars = {}): string {
  const message = MESSAGES[lang][key] ?? MESSAGES.ru[key]
  if (message === undefined) return key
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

/**
 * Language of the code outside React (date formatters, status labels in src/lib). I18nProvider sets
 * it before its children render; components that show such labels call useI18n(), so they re-render
 * when the language changes.
 */
let currentLanguage: Language = 'ru'

export function setCurrentLanguage(lang: Language): void {
  currentLanguage = lang
}

export function currentLang(): Language {
  return currentLanguage
}

/** translate() in the current language, for helpers that are not components. */
export function tr(key: MessageKey, vars?: Vars): string {
  return translate(currentLanguage, key, vars)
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
