import { useEffect, useMemo, useState, type ReactNode } from 'react'
import type { Language } from './messages'
import { I18nContext, STORAGE_KEY, storedLanguage, translate, type I18n } from './use-i18n'

/** Keeps the chosen language in localStorage and in <html lang> (screen readers, hyphenation). */
export function I18nProvider({ children, initial }: { children: ReactNode; initial?: Language }) {
  const [lang, setLangState] = useState<Language>(() => initial ?? storedLanguage())

  useEffect(() => {
    document.documentElement.lang = lang
  }, [lang])

  const value = useMemo<I18n>(
    () => ({
      lang,
      setLang: (next) => {
        setLangState(next)
        try {
          localStorage.setItem(STORAGE_KEY, next)
        } catch {
          // Private mode: the choice lasts until the tab is closed.
        }
      },
      t: (key, vars) => translate(lang, key, vars),
    }),
    [lang],
  )

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>
}
