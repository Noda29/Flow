import { useQueryClient } from '@tanstack/react-query'
import { Bell, BellOff } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import {
  getNotificationsQueryKey,
  getUnreadCountQueryKey,
  useNotifications,
  useMarkAllRead,
  useMarkRead,
  useUnreadCount,
} from '@/api/generated/notifications/notifications'
import { EmptyState, ErrorState, ListSkeleton } from '@/components/states'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import { notificationStyle } from './notification-style'
import { useI18n } from '@/i18n/use-i18n'
import { formatDateTime } from '@/lib/format'

const PARAMS = { page: 0, size: 10 }

/** Bell in the topbar: unread badge (polled every 30 s) and a dropdown with the last 10 notifications. */
export function NotificationsMenu() {
  const [open, setOpen] = useState(false)
  const rootRef = useRef<HTMLDivElement>(null)
  const queryClient = useQueryClient()
  const { t } = useI18n()

  const unread = useUnreadCount({ query: { refetchInterval: 30_000 } })
  const list = useNotifications(PARAMS, { query: { enabled: open } })
  const count = unread.data?.unread ?? 0

  // Both mutations change the badge and the list: refetch them afterwards.
  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: getUnreadCountQueryKey() })
    void queryClient.invalidateQueries({ queryKey: getNotificationsQueryKey(PARAMS) })
  }
  const markRead = useMarkRead({ mutation: { onSuccess: refresh } })
  const markAll = useMarkAllRead({ mutation: { onSuccess: refresh } })

  // Close on click outside and on Escape.
  useEffect(() => {
    if (!open) return
    const onPointer = (e: PointerEvent) => {
      if (!rootRef.current?.contains(e.target as Node)) setOpen(false)
    }
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('pointerdown', onPointer)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onPointer)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  const items = list.data?.items ?? []

  return (
    <div ref={rootRef} className="relative">
      <Button
        variant="ghost"
        size="icon"
        aria-label={t('notifications.button', { n: count })}
        aria-expanded={open}
        aria-haspopup="dialog"
        className="relative"
        onClick={() => setOpen((v) => !v)}
      >
        <Bell className="size-5" />
        {count > 0 && (
          <span className="absolute top-1.5 right-1.5 grid min-w-4 place-items-center rounded-full bg-danger px-1 text-[10px] font-bold text-white">
            {count > 99 ? '99+' : count}
          </span>
        )}
      </Button>

      {open && (
        <div
          role="dialog"
          aria-label={t('notifications.title')}
          className="fixed inset-x-3 top-16 z-50 rounded-card border border-border bg-surface p-3 shadow-card sm:absolute sm:inset-x-auto sm:top-12 sm:right-0 sm:w-96"
        >
          <div className="mb-2 flex items-center justify-between gap-2 px-1">
            <h2 className="font-semibold">{t('notifications.title')}</h2>
            {count > 0 && (
              <Button variant="link" size="sm" className="h-auto px-0" disabled={markAll.isPending} onClick={() => markAll.mutate()}>
                {t('notifications.readAll')}
              </Button>
            )}
          </div>

          <div className="max-h-[60vh] overflow-y-auto">
            {list.isPending ? (
              <ListSkeleton rows={3} />
            ) : list.isError ? (
              <ErrorState onRetry={() => list.refetch()} className="py-4" />
            ) : items.length === 0 ? (
              <EmptyState icon={<BellOff className="size-6" />} title={t('notifications.empty')} className="py-4" />
            ) : (
              <ul className="flex flex-col gap-1">
                {items.map((n) => {
                  const { icon: Icon, className: iconClass } = notificationStyle(n.type)
                  return (
                    <li key={n.id}>
                      <button
                        className={cn(
                          'w-full rounded-control p-3 text-left transition-colors hover:bg-surface-muted',
                          !n.read && 'bg-primary-soft/50',
                        )}
                        onClick={() => !n.read && n.id !== undefined && markRead.mutate({ notificationId: n.id })}
                      >
                        <div className="flex items-start gap-2">
                          <span className={cn('grid size-8 shrink-0 place-items-center rounded-full', iconClass)}>
                            <Icon className="size-4" aria-hidden />
                          </span>
                          <div className="min-w-0 flex-1">
                            <p className="text-sm font-semibold">{n.title}</p>
                            {n.body && <p className="text-sm text-muted-foreground">{n.body}</p>}
                            {n.createdAt && (
                              <p className="mt-1 text-xs text-muted-foreground">{formatDateTime(n.createdAt)}</p>
                            )}
                          </div>
                          {!n.read && <span className="mt-1.5 size-2 shrink-0 rounded-full bg-primary" aria-label={t('notifications.new')} />}
                        </div>
                      </button>
                    </li>
                  )
                })}
              </ul>
            )}
          </div>
        </div>
      )}
    </div>
  )
}
