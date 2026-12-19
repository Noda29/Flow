import { NavLink } from 'react-router'
import { useAuth } from '@/auth/use-auth'
import { useI18n } from '@/i18n/use-i18n'
import { canAccess } from '@/auth/roles'
import { cn } from '@/lib/utils'
import { Logo } from './logo'
import { NAV_ITEMS } from './nav-items'

export function Sidebar({ onNavigate }: { onNavigate?: () => void }) {
  const { role } = useAuth()
  const { t } = useI18n()
  const items = NAV_ITEMS.filter((item) => !item.areas || item.areas.some((area) => canAccess(role, area))).map(
    (item) => ({ ...item, ...(role ? item.byRole?.[role] : undefined) }),
  )

  return (
    <nav aria-label={t('nav.mainMenu')} className="flex h-full min-h-0 flex-col gap-4 rounded-card bg-surface/70 p-4 shadow-card backdrop-blur">
      <Logo className="shrink-0 px-3 pt-2" />
      {/* Up to 10 items: on a short screen (or the phone drawer) the list scrolls instead of being cut off. */}
      <ul className="-mx-1 flex min-h-0 flex-1 flex-col gap-0.5 overflow-y-auto px-1">
        {items.map(({ to, labelKey, icon: Icon }) => (
          <li key={to}>
            <NavLink
              to={to}
              end={to === '/'}
              onClick={onNavigate}
              className={({ isActive }) =>
                cn(
                  'flex items-center gap-3 rounded-control px-3 py-2 text-[15px] font-medium transition-colors',
                  isActive ? 'bg-primary text-primary-foreground shadow-card' : 'text-foreground hover:bg-primary-soft',
                )
              }
            >
              <Icon className="size-5 shrink-0" aria-hidden />
              <span className="min-w-0 truncate">{t(labelKey)}</span>
            </NavLink>
          </li>
        ))}
      </ul>
    </nav>
  )
}
