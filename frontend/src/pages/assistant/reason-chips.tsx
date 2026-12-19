import { localizeFactor, localizeReason } from '@/i18n/server-text'
import { useI18n } from '@/i18n/use-i18n'

/** Why the ML model rates a task as risky: up to three short reasons from the backend, shown as compact chips. */
export function ReasonChips({
  reasons,
  label,
  kind = 'reason',
}: {
  reasons: string[] | undefined
  label?: string
  /** «factor» for the radar, «reason» for task risks: the two use different sentences. */
  kind?: 'reason' | 'factor'
}) {
  const { t, lang } = useI18n()
  const localize = kind === 'factor' ? localizeFactor : localizeReason
  if (!reasons || reasons.length === 0) return null
  return (
    <ul aria-label={label ?? t('assistant.reasons')} className="flex flex-wrap gap-1">
      {reasons.map((reason) => {
        const text = localize(reason, lang)
        return (
          <li key={reason} className="max-w-full truncate rounded-full bg-surface-muted px-2 py-0.5 text-xs text-muted-foreground" title={text}>
            {text}
          </li>
        )
      })}
    </ul>
  )
}
