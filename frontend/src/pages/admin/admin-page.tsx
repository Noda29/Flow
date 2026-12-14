import { NavLink, Navigate, useParams } from 'react-router'
import { Card } from '@/components/ui/card'
import { cn } from '@/lib/utils'
import { RoomsSection, SubjectsSection } from './catalog-section'
import { CoursesSection } from './courses-section'
import { GroupsSection } from './groups-section'
import { LessonsSection } from './lessons-section'
import { PaymentsSection } from './payments-section'
import { UsersSection } from './users-section'

const TABS = [
  { slug: 'users', label: 'Пользователи', Section: UsersSection },
  { slug: 'groups', label: 'Группы', Section: GroupsSection },
  { slug: 'subjects', label: 'Предметы', Section: SubjectsSection },
  { slug: 'rooms', label: 'Аудитории', Section: RoomsSection },
  { slug: 'courses', label: 'Курсы', Section: CoursesSection },
  { slug: 'lessons', label: 'Занятия', Section: LessonsSection },
  { slug: 'payments', label: 'Начисления', Section: PaymentsSection },
] as const

/** Lite admin (issue #16): plain forms and tables over /api/admin/**. Access is gated in the router. */
export function AdminPage() {
  const { tab = 'users' } = useParams()
  const current = TABS.find((t) => t.slug === tab)
  if (!current) return <Navigate to="/admin" replace />
  const { Section } = current

  return (
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_18rem] [&>*]:min-w-0">
      <aside className="xl:order-2">
        <Card className="p-3">
          <h2 className="hidden py-2 text-center font-semibold xl:block">Администрирование</h2>
          <nav aria-label="Разделы администрирования" className="flex gap-2 overflow-x-auto xl:flex-col">
            {TABS.map((t) => (
              <NavLink
                key={t.slug}
                to={t.slug === 'users' ? '/admin' : `/admin/${t.slug}`}
                end
                className={cn(
                  'shrink-0 rounded-control px-4 py-3 font-medium whitespace-nowrap transition-colors',
                  t.slug === current.slug ? 'bg-primary text-primary-foreground' : 'bg-surface hover:bg-primary-soft',
                )}
              >
                {t.label}
              </NavLink>
            ))}
          </nav>
        </Card>
      </aside>
      <section className="flex flex-col gap-4">
        <h1 className="text-2xl font-bold">{current.label}</h1>
        <Section />
      </section>
    </div>
  )
}
