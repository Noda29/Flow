import { AlertCircle } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { useI18n } from '@/i18n/use-i18n'

/** Red «Просрочено» badge for task cards; show it when `isOverdue(...)` from `@/lib/format` is true. */
export function OverdueBadge({ className }: { className?: string }) {
  const { t } = useI18n()
  return (
    <Badge tone="red" className={className}>
      <AlertCircle className="size-3.5" aria-hidden />
      {t('overdue')}
    </Badge>
  )
}
