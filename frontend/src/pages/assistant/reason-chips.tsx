import { useI18n } from '@/i18n/use-i18n'

/** Why the ML model rates a task as risky: up to three short reasons from the backend, shown as compact chips. */
export function ReasonChips({
  reasons,
  label,
}: {
  reasons: string[] | undefined
  label?: string
}) {
  const { t } = useI18n()
  if (!reasons || reasons.length === 0) return null
  return (
    <ul aria-label={label ?? t('assistant.reasons')} className="flex flex-wrap gap-1">
      {reasons.map((reason) => (
        <li key={reason} className="max-w-full truncate rounded-full bg-surface-muted px-2 py-0.5 text-xs text-muted-foreground" title={reason}>
          {reason}
        </li>
      ))}
    </ul>
  )
}
