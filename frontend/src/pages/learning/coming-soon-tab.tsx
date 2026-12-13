import { Sparkles } from 'lucide-react'
import { EmptyState } from '@/components/states'

export function ComingSoonTab({ title, text }: { title: string; text: string }) {
  return (
    <section>
      <h1 className="text-2xl font-bold">{title}</h1>
      <EmptyState icon={<Sparkles className="size-6" />} title="Скоро" description={text} />
    </section>
  )
}
