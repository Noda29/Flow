import {
  BookOpen,
  CalendarDays,
  Clapperboard,
  House,
  Lightbulb,
  ListChecks,
  Radar,
  ShieldCheck,
  Star,
  Trophy,
  UsersRound,
  type LucideIcon,
} from 'lucide-react'
import type { ACCESS } from '@/auth/roles'
import type { MessageKey } from '@/i18n/messages'

export type NavItem = {
  to: string
  /** Text from the i18n dictionaries (RU / EN / KG). */
  labelKey: MessageKey
  icon: LucideIcon
  /** If set, the item is shown only to roles allowed in ACCESS[area]. */
  area?: keyof typeof ACCESS
}

/** Sidebar order from docs/design/dashboard.jpg. */
export const NAV_ITEMS: NavItem[] = [
  { to: '/', labelKey: 'nav.home', icon: House },
  { to: '/learning', labelKey: 'nav.learning', icon: BookOpen, area: 'learning' },
  { to: '/tasks', labelKey: 'nav.tasks', icon: ListChecks },
  { to: '/notes', labelKey: 'nav.notes', icon: Lightbulb },
  { to: '/community', labelKey: 'nav.community', icon: UsersRound },
  { to: '/feed', labelKey: 'nav.feed', icon: Clapperboard },
  { to: '/portfolio', labelKey: 'nav.portfolio', icon: Star },
  { to: '/calendar', labelKey: 'nav.calendar', icon: CalendarDays },
  { to: '/progress', labelKey: 'nav.progress', icon: Trophy, area: 'progress' },
  { to: '/assistant', labelKey: 'nav.riskRadar', icon: Radar, area: 'riskRadar' },
  { to: '/admin', labelKey: 'nav.admin', icon: ShieldCheck, area: 'admin' },
]
