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

export type NavItem = {
  to: string
  label: string
  icon: LucideIcon
  /** If set, the item is shown only to roles allowed in ACCESS[area]. */
  area?: keyof typeof ACCESS
}

/** Sidebar order from docs/design/dashboard.jpg. */
export const NAV_ITEMS: NavItem[] = [
  { to: '/', label: 'Главная', icon: House },
  { to: '/learning', label: 'Обучение', icon: BookOpen, area: 'learning' },
  { to: '/tasks', label: 'Задачи', icon: ListChecks },
  { to: '/notes', label: 'Идеи', icon: Lightbulb },
  { to: '/community', label: 'Сообщество', icon: UsersRound },
  { to: '/feed', label: 'Лента', icon: Clapperboard },
  { to: '/portfolio', label: 'Портфолио', icon: Star },
  { to: '/calendar', label: 'Календарь', icon: CalendarDays },
  { to: '/progress', label: 'Прогресс', icon: Trophy, area: 'progress' },
  { to: '/assistant', label: 'Радар рисков', icon: Radar, area: 'riskRadar' },
  { to: '/admin', label: 'Администрирование', icon: ShieldCheck, area: 'admin' },
]
