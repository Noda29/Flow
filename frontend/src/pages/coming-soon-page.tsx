import { Sparkles } from 'lucide-react'
import { Card } from '@/components/ui/card'
import { EmptyState } from '@/components/states'

/** Placeholder for screens owned by other team members or Stretch features («Скоро»). */
export function ComingSoonPage({ title }: { title: string }) {
  return (
    <Card>
      <h1 className="text-2xl font-bold">{title}</h1>
      <EmptyState
        icon={<Sparkles className="size-6" />}
        title="Скоро"
        description="Этот раздел появится в одной из ближайших версий FLOW."
      />
    </Card>
  )
}
