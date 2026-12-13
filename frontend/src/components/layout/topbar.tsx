import { LogOut, Menu, Music, Search } from 'lucide-react'
import { useAuth } from '@/auth/use-auth'
import { ROLE_LABELS } from '@/auth/roles'
import { Button } from '@/components/ui/button'
import { Avatar } from '@/components/ui/avatar'
import { NotificationsMenu } from './notifications-menu'

export function Topbar({ onOpenMenu }: { onOpenMenu: () => void }) {
  const { user, role, signOut } = useAuth()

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
        <NotificationsMenu />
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
