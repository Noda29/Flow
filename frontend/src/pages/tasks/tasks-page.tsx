import { useAuth } from '@/auth/use-auth'
import { canAccess } from '@/auth/roles'
import { Card } from '@/components/ui/card'
import { EmptyState } from '@/components/states'
import { AuthoredTasks } from './authored-tasks'
import { MyTasks } from './my-tasks'

/** docs/design/tasks.jpg — «Мои задачи». Students see their assignments, teachers the tasks they authored. */
export function TasksPage() {
  const { role } = useAuth()

  if (canAccess(role, 'tasksMy')) return <MyTasks />
  if (canAccess(role, 'tasksAuthored')) return <AuthoredTasks />
  return (
    <Card>
      <h1 className="text-2xl font-bold">Задачи</h1>
      <EmptyState title="Для вашей роли задач нет" description="Задачи назначаются студентам и создаются преподавателями." />
    </Card>
  )
}
