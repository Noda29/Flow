import type { InputHTMLAttributes, ReactNode } from 'react'
import { cn } from '@/lib/utils'

type InputProps = InputHTMLAttributes<HTMLInputElement> & {
  /** Icon shown inside the field on the left. */
  icon?: ReactNode
  /** Element inside the field on the right (e.g. show-password toggle). */
  trailing?: ReactNode
}

export function Input({ className, icon, trailing, ...props }: InputProps) {
  return (
    <div
      className={cn(
        'flex h-12 items-center gap-3 rounded-control border border-input bg-surface-muted px-4 focus-within:border-primary',
        className,
      )}
    >
      {icon && <span className="text-primary">{icon}</span>}
      <input
        className="h-full min-w-0 flex-1 bg-transparent text-sm outline-none placeholder:text-muted-foreground"
        {...props}
      />
      {trailing}
    </div>
  )
}
