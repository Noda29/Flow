import { useAuth } from '@/auth/use-auth'
import { canAccess } from '@/auth/roles'
import { Card } from '@/components/ui/card'
import { EmptyState } from '@/components/states'
import { AuthoredTasks } from './authored-tasks'
import { MyTasks } from './my-tasks'
import { useI18n } from '@/i18n/use-i18n'

/** docs/design/tasks.jpg — «Мои задачи». Students see their assignments, teachers the tasks they authored. */
export function TasksPage() {
  const { role } = useAuth()
  const { t } = useI18n()

  if (canAccess(role, 'tasksMy')) return <MyTasks />
  if (canAccess(role, 'tasksAuthored')) return <AuthoredTasks />
  return (
    <Card>
      <h1 className="text-2xl font-bold">{t('tasks.title')}</h1>
      <EmptyState title={t('tasks.noRole')} description={t('tasks.noRoleHint')} />
    </Card>
  )
}
