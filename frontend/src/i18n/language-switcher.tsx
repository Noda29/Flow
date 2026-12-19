import { Languages } from 'lucide-react'
import { useI18n } from './use-i18n'
import { LANGUAGE_LABELS, LANGUAGES, type Language } from './messages'

/** RU / EN / KG in the top bar. A native <select> stays small on a 360 px phone. */
export function LanguageSwitcher() {
  const { lang, setLang, t } = useI18n()

  return (
    <label className="flex h-10 items-center gap-1 rounded-control px-2 text-sm font-semibold text-foreground hover:bg-primary-soft">
      <Languages className="size-4 text-primary" aria-hidden />
      <select
        aria-label={t('lang.label')}
        value={lang}
        onChange={(e) => setLang(e.target.value as Language)}
        className="cursor-pointer bg-transparent outline-none"
      >
        {LANGUAGES.map((l) => (
          <option key={l} value={l} title={LANGUAGE_LABELS[l].name}>
            {LANGUAGE_LABELS[l].short}
          </option>
        ))}
      </select>
    </label>
  )
}
