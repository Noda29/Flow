import { cn } from '@/lib/utils'

/** FLOW wordmark with the violet sparkle and the tagline, as on every mockup. */
export function Logo({ className, compact = false }: { className?: string; compact?: boolean }) {
  return (
    <div className={cn('inline-flex flex-col leading-none select-none', className)} aria-label="FLOW — знания в движении">
      <span className="relative w-fit text-3xl font-extrabold tracking-tight text-foreground">
        FLOW
        <svg viewBox="0 0 24 24" className="absolute -top-2 -right-4 size-5 fill-primary" aria-hidden>
          <path d="M12 0c.6 5.6 3.4 8.4 9 9-5.6.6-8.4 3.4-9 9-.6-5.6-3.4-8.4-9-9 5.6-.6 8.4-3.4 9-9Z" />
        </svg>
      </span>
      {!compact && <span className="mt-1 text-[10px] font-semibold text-muted-foreground">знания в движении</span>}
    </div>
  )
}
