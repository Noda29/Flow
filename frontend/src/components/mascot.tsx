import { cn } from '@/lib/utils'

/** «Флоу», the friendly assistant from the mockups, drawn as a light SVG (no heavy 3D image). */
export function Mascot({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 200 220" className={cn('drop-shadow-xl', className)} aria-hidden>
      <defs>
        <radialGradient id="mascot-body" cx="40%" cy="35%" r="70%">
          <stop offset="0" stopColor="#ffffff" />
          <stop offset="1" stopColor="#e4e2f4" />
        </radialGradient>
      </defs>
      <path d="M70 52 60 10l28 30M130 52l10-42-28 30" fill="#6c63f6" />
      <ellipse cx="100" cy="120" rx="80" ry="90" fill="url(#mascot-body)" />
      <path d="M68 100q10-10 20 0M112 100q10-10 20 0" stroke="#16151d" strokeWidth="5" fill="none" strokeLinecap="round" />
      <path d="M88 122q12 12 24 0" stroke="#16151d" strokeWidth="5" fill="none" strokeLinecap="round" />
      <rect x="45" y="140" width="110" height="62" rx="10" fill="#6c63f6" />
      <path d="M100 160c1 8 4 11 12 12-8 1-11 4-12 12-1-8-4-11-12-12 8-1 11-4 12-12Z" fill="#ffffff" opacity=".85" />
    </svg>
  )
}
