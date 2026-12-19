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
  const items = NAV_ITEMS.filter((item) => !item.area || canAccess(role, item.area))

  return (
    <nav aria-label={t('nav.mainMenu')} className="flex h-full flex-col gap-6 rounded-card bg-surface/70 p-4 shadow-card backdrop-blur">
      <Logo className="px-3 pt-2" />
      <ul className="flex flex-col gap-1">
        {items.map(({ to, labelKey, icon: Icon }) => (
          <li key={to}>
            <NavLink
              to={to}
              end={to === '/'}
              onClick={onNavigate}
              className={({ isActive }) =>
                cn(
                  'flex items-center gap-3 rounded-control px-3 py-2.5 text-[15px] font-medium transition-colors',
                  isActive ? 'bg-primary text-primary-foreground shadow-card' : 'text-foreground hover:bg-primary-soft',
                )
              }
            >
              <Icon className="size-5" aria-hidden />
              {t(labelKey)}
            </NavLink>
          </li>
        ))}
      </ul>
    </nav>
  )
}
