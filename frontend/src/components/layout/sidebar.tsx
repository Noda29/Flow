import { NavLink } from 'react-router'
import { useAuth } from '@/auth/use-auth'
import { canAccess } from '@/auth/roles'
import { cn } from '@/lib/utils'
import { Logo } from './logo'
import { NAV_ITEMS } from './nav-items'

export function Sidebar({ onNavigate }: { onNavigate?: () => void }) {
  const { role } = useAuth()
  const items = NAV_ITEMS.filter((item) => !item.area || canAccess(role, item.area))

  return (
    <nav aria-label="Основное меню" className="flex h-full flex-col gap-6 rounded-card bg-surface/70 p-4 shadow-card backdrop-blur">
      <Logo className="px-3 pt-2" />
      <ul className="flex flex-col gap-1">
        {items.map(({ to, label, icon: Icon }) => (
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
              {label}
            </NavLink>
          </li>
        ))}
      </ul>
    </nav>
  )
}
