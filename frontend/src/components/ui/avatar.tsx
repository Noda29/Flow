import { cn } from '@/lib/utils'

const COLORS = ['bg-primary', 'bg-accent-orange', 'bg-accent-green', 'bg-accent-blue', 'bg-accent-pink']

/** Round avatar with the first letter of the name; the colour is stable for the same name. */
export function Avatar({ name, className }: { name: string; className?: string }) {
  const letter = name.trim().charAt(0).toUpperCase() || '?'
  const hash = [...name].reduce((sum, ch) => sum + ch.charCodeAt(0), 0)
  return (
    <span
      aria-hidden
      className={cn(
        'grid size-10 shrink-0 place-items-center rounded-full text-base font-semibold text-white',
        COLORS[hash % COLORS.length],
        className,
      )}
    >
      {letter}
    </span>
  )
}
