import type { ReactNode, SelectHTMLAttributes } from 'react'
import { problemMessage } from '@/api/http'
import { Input } from '@/components/ui/input'
import { cn } from '@/lib/utils'
import { useI18n } from '@/i18n/use-i18n'

/** Backend validation / conflict errors (RFC 7807 ProblemDetail) shown under a form. */
export function FormError({ error }: { error: unknown }) {
  if (!error) return null
  return (
    <p role="alert" className="rounded-control bg-danger-soft px-3 py-2 text-sm text-danger">
      {problemMessage(error)}
    </p>
  )
}

export function FormSuccess({ children }: { children: ReactNode }) {
  return (
    <p role="status" className="rounded-control bg-primary-soft px-3 py-2 text-sm text-primary">
      {children}
    </p>
  )
}

type TextFieldProps = Omit<React.InputHTMLAttributes<HTMLInputElement>, 'onChange'> & {
  label: string
  onValueChange: (value: string) => void
}

export function TextField({ label, onValueChange, className, ...props }: TextFieldProps) {
  return (
    <label className={cn('flex flex-col gap-1 text-sm font-medium', className)}>
      {label}
      <Input onChange={(e) => onValueChange(e.target.value)} {...props} />
    </label>
  )
}

type SelectFieldProps = Omit<SelectHTMLAttributes<HTMLSelectElement>, 'onChange'> & {
  label: string
  options: { value: string | number; label: string }[]
  onValueChange: (value: string) => void
  placeholder?: string
}

export function SelectField({ label, options, onValueChange, placeholder, className, ...props }: SelectFieldProps) {
  const { t } = useI18n()
  return (
    <label className={cn('flex flex-col gap-1 text-sm font-medium', className)}>
      {label}
      <select
        onChange={(e) => onValueChange(e.target.value)}
        className="h-12 rounded-control border border-input bg-surface-muted px-3 text-sm outline-none focus:border-primary"
        {...props}
      >
        <option value="">{placeholder ?? t('admin.choose')}</option>
        {options.map((o) => (
          <option key={o.value} value={o.value}>
            {o.label}
          </option>
        ))}
      </select>
    </label>
  )
}
