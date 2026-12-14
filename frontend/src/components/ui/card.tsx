import type { HTMLAttributes, ReactNode } from 'react'
import { cn } from '@/lib/utils'

export function Card({ className, ...props }: HTMLAttributes<HTMLDivElement>) {
  return (
    <div
      className={cn('rounded-card border border-white/70 bg-surface/80 p-4 shadow-card backdrop-blur', className)}
      {...props}
    />
  )
}

type CardHeaderProps = {
  title: ReactNode
  /** Optional link or button on the right, like «Все задачи ›» on the mockups. */
  action?: ReactNode
  className?: string
}

export function CardHeader({ title, action, className }: CardHeaderProps) {
  return (
    <div className={cn('mb-3 flex items-center justify-between gap-2', className)}>
      <h2 className="text-base font-semibold">{title}</h2>
      {action}
    </div>
  )
}
