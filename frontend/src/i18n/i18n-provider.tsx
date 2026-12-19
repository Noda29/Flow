import { useEffect, useMemo, useState, type ReactNode } from 'react'
import type { Language } from './messages'
import { I18nContext, STORAGE_KEY, setCurrentLanguage, storedLanguage, translate, type I18n } from './use-i18n'

const TITLE_KEY = 'app.title'

/** Keeps the chosen language in localStorage, in <html lang> (screen readers, hyphenation) and in the tab title. */
export function I18nProvider({ children, initial }: { children: ReactNode; initial?: Language }) {
  const [lang, setLangState] = useState<Language>(() => initial ?? storedLanguage())
  // Before the children render: helpers in src/lib read it while they render.
  setCurrentLanguage(lang)

  useEffect(() => {
    document.documentElement.lang = lang
    document.title = translate(lang, TITLE_KEY)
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

