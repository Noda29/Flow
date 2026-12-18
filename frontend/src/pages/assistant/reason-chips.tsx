/** Why the ML model rates a task as risky: up to three short reasons from the backend, shown as compact chips. */
export function ReasonChips({
  reasons,
  label = 'Причины риска',
}: {
  reasons: string[] | undefined
  label?: string
}) {
  if (!reasons || reasons.length === 0) return null
  return (
    <ul aria-label={label} className="flex flex-wrap gap-1">
      {reasons.map((reason) => (
        <li key={reason} className="max-w-full truncate rounded-full bg-surface-muted px-2 py-0.5 text-xs text-muted-foreground" title={reason}>
          {reason}
        </li>
      ))}
    </ul>
  )
}
