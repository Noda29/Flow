import type { ReactNode } from 'react'

/** Label above a form control, shared by the create/edit forms of the screens. */
export function FormField({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="flex flex-col gap-1 text-sm font-medium">
      {label}
      {children}
    </label>
  )
}

/** Plain styled control for <textarea>/<select>/datetime inputs: same look as `Input` without its icon slots. */
export const CONTROL_CLASS =
  'rounded-control border border-input bg-surface-muted px-4 py-2.5 text-sm font-normal outline-none focus:border-primary'
