import { ChevronRight } from 'lucide-react'
import { Link } from 'react-router'

/** «Все задачи ›» style link in card headers. */
export function MoreLink({ to, children }: { to: string; children: string }) {
  return (
    <Link to={to} className="inline-flex shrink-0 items-center gap-0.5 text-sm font-medium whitespace-nowrap text-primary hover:underline">
      {children}
      <ChevronRight className="size-4" aria-hidden />
    </Link>
  )
}
