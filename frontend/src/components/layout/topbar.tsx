import { Bell, LogOut, Menu, Music, Search } from 'lucide-react'
import { useUnreadCount } from '@/api/generated/notifications/notifications'
import { useAuth } from '@/auth/use-auth'
import { ROLE_LABELS } from '@/auth/roles'
import { Button } from '@/components/ui/button'
import { Avatar } from '@/components/ui/avatar'

export function Topbar({ onOpenMenu }: { onOpenMenu: () => void }) {
  const { user, role, signOut } = useAuth()
  // Lite polling instead of WebSocket, same as community: refresh the badge every 30 s.
  const unread = useUnreadCount({ query: { refetchInterval: 30_000 } })
  const count = unread.data?.unread ?? 0

  return (
    <header className="flex items-center gap-2 sm:gap-3">
      <Button variant="ghost" size="icon" className="lg:hidden" aria-label="Открыть меню" onClick={onOpenMenu}>
        <Menu className="size-5" />
      </Button>

      {/* Global search is a Stretch feature: shown disabled until it exists. */}
      <label className="hidden h-11 max-w-sm flex-1 items-center gap-2 rounded-control bg-surface/70 px-4 text-muted-foreground md:flex">
        <Search className="size-5" aria-hidden />
        <input
          disabled
          placeholder="Поиск по платформе — скоро"
          className="w-full bg-transparent text-sm outline-none placeholder:text-muted-foreground"
        />
      </label>

      <div className="ml-auto flex items-center gap-1 sm:gap-2">
        <Button variant="ghost" size="icon" aria-label={`Уведомления: ${count}`} className="relative">
          <Bell className="size-5" />
          {count > 0 && (
            <span className="absolute top-1.5 right-1.5 grid min-w-4 place-items-center rounded-full bg-danger px-1 text-[10px] font-bold text-white">
              {count > 99 ? '99+' : count}
            </span>
          )}
        </Button>
        <Button variant="ghost" className="hidden sm:inline-flex" disabled title="Скоро">
          <Music className="size-5 text-primary" />
          Фокус-режим
        </Button>

        <div className="flex items-center gap-3 pl-1">
          <Avatar name={user?.fullName ?? ''} />
          <div className="hidden leading-tight sm:block">
            <p className="text-sm font-semibold">{user?.fullName}</p>
            <p className="text-xs text-muted-foreground">{role ? ROLE_LABELS[role] : ''}</p>
          </div>
        </div>
        <Button variant="ghost" size="icon" aria-label="Выйти" onClick={signOut}>
          <LogOut className="size-5" />
        </Button>
      </div>
    </header>
  )
}
