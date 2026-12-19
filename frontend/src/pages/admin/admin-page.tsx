import { NavLink, Navigate, useParams } from 'react-router'
import { Card } from '@/components/ui/card'
import { cn } from '@/lib/utils'
import { RoomsSection, SubjectsSection } from './catalog-section'
import { CoursesSection } from './courses-section'
import { GroupsSection } from './groups-section'
import { LessonsSection } from './lessons-section'
import { PaymentsSection } from './payments-section'
import { UsersSection } from './users-section'
import { useI18n } from '@/i18n/use-i18n'

const TABS = [
  { slug: 'users', label: 'admin.tab.users', Section: UsersSection },
  { slug: 'groups', label: 'admin.tab.groups', Section: GroupsSection },
  { slug: 'subjects', label: 'admin.tab.subjects', Section: SubjectsSection },
  { slug: 'rooms', label: 'admin.tab.rooms', Section: RoomsSection },
  { slug: 'courses', label: 'admin.tab.courses', Section: CoursesSection },
  { slug: 'lessons', label: 'admin.tab.lessons', Section: LessonsSection },
  { slug: 'payments', label: 'admin.tab.payments', Section: PaymentsSection },
] as const

/** Lite admin (issue #16): plain forms and tables over /api/admin/**. Access is gated in the router. */
export function AdminPage() {
  const { t } = useI18n()
  const { tab = 'users' } = useParams()
  const current = TABS.find((item) => item.slug === tab)
  if (!current) return <Navigate to="/admin" replace />
  const { Section } = current

  return (
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_18rem] [&>*]:min-w-0">
      <aside className="xl:order-2">
        <Card className="p-3">
          <h2 className="hidden py-2 text-center font-semibold xl:block">{t('nav.admin')}</h2>
          <nav aria-label={t('admin.sections')} className="flex gap-2 overflow-x-auto xl:flex-col">
            {TABS.map((item) => (
              <NavLink
                key={item.slug}
                to={item.slug === 'users' ? '/admin' : `/admin/${item.slug}`}
                end
                className={cn(
                  'shrink-0 rounded-control px-4 py-3 font-medium whitespace-nowrap transition-colors',
                  item.slug === current.slug ? 'bg-primary text-primary-foreground' : 'bg-surface hover:bg-primary-soft',
                )}
              >
                {t(item.label)}
              </NavLink>
            ))}
          </nav>
        </Card>
      </aside>
      <section className="flex flex-col gap-4">
        <h1 className="text-2xl font-bold">{t(current.label)}</h1>
        <Section />
      </section>
    </div>
  )
}
