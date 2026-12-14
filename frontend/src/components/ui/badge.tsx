import { cva, type VariantProps } from 'class-variance-authority'
import type { HTMLAttributes } from 'react'
import { cn } from '@/lib/utils'

const badgeVariants = cva('inline-flex items-center gap-1 rounded-full px-3 py-1 text-xs font-medium', {
  variants: {
    tone: {
      violet: 'bg-primary-soft text-primary',
      orange: 'bg-warning-soft text-accent-orange',
      green: 'bg-success-soft text-success',
      red: 'bg-danger-soft text-danger',
      gray: 'bg-surface-muted text-muted-foreground',
    },
  },
  defaultVariants: { tone: 'violet' },
})

type BadgeProps = HTMLAttributes<HTMLSpanElement> & VariantProps<typeof badgeVariants>

export function Badge({ className, tone, ...props }: BadgeProps) {
  return <span className={cn(badgeVariants({ tone }), className)} {...props} />
}
