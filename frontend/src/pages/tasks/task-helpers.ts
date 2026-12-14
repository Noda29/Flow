import type { StudentTaskResponse } from '@/api/generated/model'

export const KIND_LABELS: Record<string, string> = {
  PERSONAL: 'Индивидуальная задача',
  TEACHER: 'От преподавателя',
  GROUP: 'Групповая задача',
}

/** What the student's button does for a task: the backend moves TODO → IN_PROGRESS → SUBMITTED (or DONE for personal). */
export function advanceLabel(task: StudentTaskResponse): string | undefined {
  if (task.status === 'TODO') return 'Взять в работу'
  if (task.status === 'IN_PROGRESS') return task.kind === 'PERSONAL' ? 'Завершить' : 'Сдать на проверку'
  return undefined
}
