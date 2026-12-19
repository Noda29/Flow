import { useMyCourses } from '@/api/generated/schedule/schedule'
import { useAuth } from '@/auth/use-auth'
import { ROLE_LABELS } from '@/auth/roles'
import { Avatar } from '@/components/ui/avatar'
import { StudentIdCard } from './student-id-card'
import { useI18n } from '@/i18n/use-i18n'

/** «Личная карточка»: who I am in the college. Data from /api/users/me (already cached by auth). */
export function ProfileTab() {
  const { user, role } = useAuth()
  const { t } = useI18n()
  const courses = useMyCourses(undefined, { query: { enabled: role === 'STUDENT' } })
  const groupCode = courses.data?.[0]?.groupCode

  const rows: [string, string | undefined][] = [
    [t('profile.fullName'), user?.fullName],
    [t('profile.email'), user?.email],
    [t('profile.role'), role ? ROLE_LABELS[role] : undefined],
    ...(role === 'STUDENT' ? [[t('profile.group'), groupCode ?? '—'] as [string, string]] : []),
  ]

  return (
    <section className="flex flex-col gap-5">
      <h1 className="text-2xl font-bold">{t('profile.title')}</h1>
      <div className="flex items-center gap-4">
        <Avatar name={user?.fullName ?? ''} className="size-16 text-2xl" />
        <div>
          <p className="text-lg font-semibold">{user?.fullName}</p>
          <p className="text-sm text-muted-foreground">{role ? ROLE_LABELS[role] : ''}</p>
        </div>
      </div>
      {role === 'STUDENT' && user?.id !== undefined && (
        <div className="max-w-md">
          <StudentIdCard userId={user.id} fullName={user.fullName ?? ''} groupCode={groupCode} />
        </div>
      )}
      <dl className="grid gap-3 sm:grid-cols-2">
        {rows.map(([label, value]) => (
          <div key={label} className="rounded-card bg-surface p-4 shadow-sm">
            <dt className="text-xs text-muted-foreground">{label}</dt>
            <dd className="mt-1 font-medium break-words">{value ?? '—'}</dd>
          </div>
        ))}
      </dl>
    </section>
  )
}
