import type { StudentTaskResponse } from '@/api/generated/model'
import { tr } from '@/i18n/use-i18n'

/** Task kinds in the current language, read when used. Unknown kinds give undefined. */
export const KIND_LABELS = Object.defineProperties({} as Record<string, string>, {
  PERSONAL: { get: () => tr('tasks.kind.PERSONAL'), enumerable: true },
  TEACHER: { get: () => tr('tasks.kind.TEACHER'), enumerable: true },
  GROUP: { get: () => tr('tasks.kind.GROUP'), enumerable: true },
})

/** What the student's button does for a task: the backend moves TODO → IN_PROGRESS → SUBMITTED (or DONE for personal). */
export function advanceLabel(task: StudentTaskResponse): string | undefined {
  if (task.status === 'TODO') return tr('tasks.start')
  if (task.status === 'IN_PROGRESS') return isSubmitStep(task) ? tr('tasks.submitForReview') : tr('tasks.finish')
  return undefined
}

/** The step that hands work in for review: it opens a form for a link and a comment. */
export function isSubmitStep(task: StudentTaskResponse): boolean {
  return task.status === 'IN_PROGRESS' && task.kind !== 'PERSONAL'
}

/** Only absolute http(s) addresses, as the backend accepts (no javascript:, file: and the like). */
export function isWebLink(value: string): boolean {
  try {
    const url = new URL(value)
    return (url.protocol === 'https:' || url.protocol === 'http:') && url.hostname !== '' && !/\s/.test(value)
  } catch {
    return false
  }
}
