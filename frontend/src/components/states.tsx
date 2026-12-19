import { AlertTriangle, Inbox } from 'lucide-react'
import type { ReactNode } from 'react'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import { useI18n } from '@/i18n/use-i18n'

/**
 * The three mandatory screen states from CLAUDE.md: loading (skeleton), empty and error.
 * Every screen and widget uses these, so they look the same everywhere.
 */

export function Skeleton({ className }: { className?: string }) {
  return <div aria-hidden className={cn('animate-pulse rounded-control bg-primary-soft/70', className)} />
}

/** A few grey bars in place of a list while data is loading. */
export function ListSkeleton({ rows = 3, className }: { rows?: number; className?: string }) {
  const { t } = useI18n()
  return (
    <div role="status" aria-label={t('state.loading')} className={cn('flex flex-col gap-3', className)}>
      {Array.from({ length: rows }, (_, i) => (
        <Skeleton key={i} className="h-16 w-full" />
      ))}
    </div>
  )
}

type EmptyStateProps = {
  title: string
  description?: string
  icon?: ReactNode
  className?: string
}

export function EmptyState({ title, description, icon, className }: EmptyStateProps) {
  return (
    <div className={cn('flex flex-col items-center gap-2 py-8 text-center', className)}>
      <span className="grid size-12 place-items-center rounded-full bg-primary-soft text-primary">
        {icon ?? <Inbox className="size-6" />}
      </span>
      <p className="font-semibold">{title}</p>
      {description && <p className="max-w-xs text-sm text-muted-foreground">{description}</p>}
    </div>
  )
}

type ErrorStateProps = {
  message?: string
  onRetry?: () => void
  className?: string
}

export function ErrorState({ message, onRetry, className }: ErrorStateProps) {
  const { t } = useI18n()
  return (
    <div role="alert" className={cn('flex flex-col items-center gap-2 py-8 text-center', className)}>
      <span className="grid size-12 place-items-center rounded-full bg-danger-soft text-danger">
        <AlertTriangle className="size-6" />
      </span>
      <p className="font-semibold">{message ?? t('state.loadError')}</p>
      {onRetry && (
        <Button variant="soft" size="sm" onClick={onRetry}>
          {t('state.retry')}
        </Button>
      )}
    </div>
  )
}

type QueryLike<T> = {
  data: T | undefined
  isPending: boolean
  isError: boolean
  refetch: () => unknown
}

type QueryStateProps<T> = {
  query: QueryLike<T>
  /** Treat the loaded data as empty (e.g. an empty array). */
  isEmpty?: (data: T) => boolean
  empty?: ReactNode
  loading?: ReactNode
  children: (data: T) => ReactNode
}

/**
 * Picks the right state for a TanStack Query result, so screens don't repeat
 * the same if/else: pending → skeleton, error → retry, empty → placeholder, else content.
 */
export function QueryState<T>({ query, isEmpty, empty, loading, children }: QueryStateProps<T>) {
  const { t } = useI18n()
  if (query.isPending) return <>{loading ?? <ListSkeleton />}</>
  if (query.isError || query.data === undefined) return <ErrorState onRetry={() => query.refetch()} />
  if (isEmpty?.(query.data)) return <>{empty ?? <EmptyState title={t('state.empty')} />}</>
  return <>{children(query.data)}</>
}
