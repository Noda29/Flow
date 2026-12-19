import type { StudentTaskResponse } from '@/api/generated/model'

export const KIND_LABELS: Record<string, string> = {
  PERSONAL: 'Индивидуальная задача',
  TEACHER: 'От преподавателя',
  GROUP: 'Групповая задача',
}

/** What the student's button does for a task: the backend moves TODO → IN_PROGRESS → SUBMITTED (or DONE for personal). */
export function advanceLabel(task: StudentTaskResponse): string | undefined {
  if (task.status === 'TODO') return 'Взять в работу'
  if (task.status === 'IN_PROGRESS') return task.kind === 'PERSONAL' ? 'Завершить' : SUBMIT_LABEL
  return undefined
}

/** The step that hands work in for review: it opens a form for a link and a comment. */
export const SUBMIT_LABEL = 'Сдать на проверку'

/** Only absolute http(s) addresses, as the backend accepts (no javascript:, file: and the like). */
export function isWebLink(value: string): boolean {
  try {
    const url = new URL(value)
    return (url.protocol === 'https:' || url.protocol === 'http:') && url.hostname !== '' && !/\s/.test(value)
  } catch {
    return false
  }
}
