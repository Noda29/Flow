import {
  BookOpen,
  CalendarDays,
  Clapperboard,
  House,
  Lightbulb,
  ListChecks,
  Radar,
  ShieldCheck,
  Sparkles,
  Star,
  Trophy,
  UsersRound,
  type LucideIcon,
} from 'lucide-react'
import type { ACCESS, Role } from '@/auth/roles'
import type { MessageKey } from '@/i18n/messages'

export type NavItem = {
  to: string
  /** Text from the i18n dictionaries (RU / EN / KG). */
  labelKey: MessageKey
  icon: LucideIcon
  /** If set, the item is shown only to roles allowed in at least one of these ACCESS areas. */
  areas?: (keyof typeof ACCESS)[]
  /** Another text and icon for some roles: the same page means something else to them. */
  byRole?: Partial<Record<Role, { labelKey: MessageKey; icon: LucideIcon }>>
}

const RADAR = { labelKey: 'nav.riskRadar', icon: Radar } as const

/** Sidebar order from docs/design/dashboard.jpg. */
export const NAV_ITEMS: NavItem[] = [
  { to: '/', labelKey: 'nav.home', icon: House },
  { to: '/learning', labelKey: 'nav.learning', icon: BookOpen, areas: ['learning'] },
  { to: '/tasks', labelKey: 'nav.tasks', icon: ListChecks },
  { to: '/notes', labelKey: 'nav.notes', icon: Lightbulb },
  { to: '/community', labelKey: 'nav.community', icon: UsersRound },
  { to: '/feed', labelKey: 'nav.feed', icon: Clapperboard },
  { to: '/portfolio', labelKey: 'nav.portfolio', icon: Star },
  { to: '/calendar', labelKey: 'nav.calendar', icon: CalendarDays },
  { to: '/progress', labelKey: 'nav.progress', icon: Trophy, areas: ['progress'] },
  // One page, two faces: the student's «Помощник Флоу», the curator's and administrator's «Радар рисков».
  // A teacher has neither (the route guard in router.tsx uses the same two areas).
  {
    to: '/assistant',
    labelKey: 'assistant.title',
    icon: Sparkles,
    areas: ['assistant', 'riskRadar'],
    byRole: { CURATOR: RADAR, ADMIN: RADAR },
  },
  { to: '/admin', labelKey: 'nav.admin', icon: ShieldCheck, areas: ['admin'] },
]
