import { AlertCircle } from 'lucide-react'
import { Badge } from '@/components/ui/badge'

/** Red «Просрочено» badge for task cards; show it when `isOverdue(...)` from `@/lib/format` is true. */
export function OverdueBadge({ className }: { className?: string }) {
  return (
    <Badge tone="red" className={className}>
      <AlertCircle className="size-3.5" aria-hidden />
      Просрочено
    </Badge>
  )
}
