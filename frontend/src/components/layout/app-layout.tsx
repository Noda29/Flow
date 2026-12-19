import { X } from 'lucide-react'
import { useState } from 'react'
import { Outlet } from 'react-router'
import { Button } from '@/components/ui/button'
import { Sidebar } from './sidebar'
import { Topbar } from './topbar'
import { useI18n } from '@/i18n/use-i18n'

/**
 * Shell of every signed-in screen: sidebar + topbar + page.
 * ≥1024 px the sidebar is a fixed column; below it slides in as a drawer from the burger button,
 * so the layout works from 360 px.
 */
export function AppLayout() {
  const [menuOpen, setMenuOpen] = useState(false)
  const { t } = useI18n()

  return (
    <div className="mx-auto flex min-h-dvh max-w-[1440px] gap-5 p-3 sm:p-5">
      <aside className="sticky top-5 hidden h-[calc(100dvh-2.5rem)] w-60 shrink-0 lg:block">
        <Sidebar />
      </aside>

      {menuOpen && (
        <div className="fixed inset-0 z-40 lg:hidden" role="dialog" aria-modal="true" aria-label={t('layout.menu')}>
          <button
            className="absolute inset-0 bg-foreground/30"
            aria-label={t('layout.closeMenu')}
            onClick={() => setMenuOpen(false)}
          />
          <div className="relative h-full w-72 max-w-[85vw] p-3">
            <Sidebar onNavigate={() => setMenuOpen(false)} />
            <Button
              variant="ghost"
              size="icon"
              className="absolute top-5 right-5"
              aria-label={t('layout.closeMenu')}
              onClick={() => setMenuOpen(false)}
            >
              <X className="size-5" />
            </Button>
          </div>
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col gap-5">
        <Topbar onOpenMenu={() => setMenuOpen(true)} />
        <main className="min-w-0 flex-1">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
