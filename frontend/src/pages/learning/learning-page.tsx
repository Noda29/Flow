import { ChevronRight, MessagesSquare, Megaphone, NotebookPen } from 'lucide-react'
import { Link, NavLink, Navigate, useParams } from 'react-router'
import { useAuth } from '@/auth/use-auth'
import { canAccess } from '@/auth/roles'
import { useI18n } from '@/i18n/use-i18n'
import { Card } from '@/components/ui/card'
import { cn } from '@/lib/utils'
import { AttendanceTab } from './attendance-tab'
import { GradesTab } from './grades-tab'
import { MaterialsTab } from './materials-tab'
import { PaymentTab } from './payment-tab'
import { ProfileTab } from './profile-tab'
import { ScheduleTab } from './schedule-tab'
import { SubjectsTab } from './subjects-tab'

const TABS = [
  { slug: 'schedule', labelKey: 'learning.tab.schedule' },
  { slug: 'subjects', labelKey: 'learning.tab.subjects' },
  { slug: 'grades', labelKey: 'learning.tab.grades', area: 'grades' },
  { slug: 'attendance', labelKey: 'learning.tab.attendance', area: 'attendance' },
  { slug: 'materials', labelKey: 'learning.tab.materials' },
  { slug: 'payment', labelKey: 'learning.tab.payment', area: 'payment' },
  { slug: 'profile', labelKey: 'learning.tab.profile' },
] as const

type TabSlug = (typeof TABS)[number]['slug']

/** docs/design/learning.jpg — «Обучение»: content on the left, «Вкладки» on the right. */
export function LearningPage() {
  const { tab = 'schedule' } = useParams()
  const { role } = useAuth()
  const { t: tr } = useI18n()
  const tabs = TABS.filter((t) => !('area' in t) || canAccess(role, t.area))
  const current = tabs.find((t) => t.slug === tab)

  if (!current) return <Navigate to="/learning" replace />

  return (
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_18rem] [&>*]:min-w-0">
      {/* On narrow screens the tabs become a horizontal scroller above the content. */}
      <aside className="flex flex-col gap-5 xl:order-2">
        <Card className="p-3">
          <h2 className="hidden py-2 text-center font-semibold xl:block">{tr('learning.tabs')}</h2>
          <nav aria-label={tr('learning.tabsNav')} className="flex gap-2 overflow-x-auto xl:flex-col">
            {tabs.map((t) => (
              <NavLink
                key={t.slug}
                to={t.slug === 'schedule' ? '/learning' : `/learning/${t.slug}`}
                end
                className={({ isActive }) =>
                  cn(
                    'flex shrink-0 items-center justify-between gap-2 rounded-control px-4 py-3 font-medium whitespace-nowrap transition-colors',
                    isActive || (t.slug === current.slug)
                      ? 'bg-primary text-primary-foreground'
                      : 'bg-surface hover:bg-primary-soft',
                  )
                }
              >
                {tr(t.labelKey)}
                <ChevronRight className="hidden size-4 xl:block" aria-hidden />
              </NavLink>
            ))}
          </nav>
        </Card>
        <QuickLinks />
      </aside>

      <Card className="min-w-0 xl:order-1">
        <TabContent slug={current.slug} />
      </Card>
    </div>
  )
}

function TabContent({ slug }: { slug: TabSlug }) {
  switch (slug) {
    case 'schedule':
      return <ScheduleTab />
    case 'subjects':
      return <SubjectsTab />
    case 'grades':
      return <GradesTab />
    case 'attendance':
      return <AttendanceTab />
    case 'materials':
      return <MaterialsTab />
    case 'payment':
      return <PaymentTab />
    case 'profile':
      return <ProfileTab />
  }
}

function QuickLinks() {
  const { t } = useI18n()
  const links = [
    { to: '/community', label: t('learning.link.community'), icon: MessagesSquare, bg: 'bg-primary' },
    { to: '/notes', label: t('learning.link.notes'), icon: NotebookPen, bg: 'bg-accent-orange' },
    { to: '/feed', label: t('learning.link.feed'), icon: Megaphone, bg: 'bg-accent-blue' },
  ]
  return (
    <Card className="hidden xl:block">
      <h2 className="mb-3 font-semibold">{t('learning.quickLinks')}</h2>
      <div className="grid grid-cols-3 gap-2">
        {links.map(({ to, label, icon: Icon, bg }) => (
          <Link key={to} to={to} className="flex min-w-0 flex-col items-center gap-1 text-center text-xs font-medium">
            <span className={cn('grid size-11 shrink-0 place-items-center rounded-control text-white', bg)}>
              <Icon className="size-5" aria-hidden />
            </span>
            {/* Long words (Kyrgyz, English) stay inside their third of the card instead of running into the next one. */}
            <span className="w-full leading-tight [overflow-wrap:anywhere] hyphens-auto">{label}</span>
          </Link>
        ))}
      </div>
    </Card>
  )
}
