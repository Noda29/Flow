import { Sparkles } from 'lucide-react'
import { Card } from '@/components/ui/card'
import { EmptyState } from '@/components/states'
import { useI18n } from '@/i18n/use-i18n'
import type { MessageKey } from '@/i18n/messages'

/** Placeholder for screens owned by other team members or Stretch features («Скоро»). */
export function ComingSoonPage({ titleKey }: { titleKey: MessageKey }) {
  const { t } = useI18n()
  return (
    <Card>
      <h1 className="text-2xl font-bold">{t(titleKey)}</h1>
      <EmptyState
        icon={<Sparkles className="size-6" />}
        title={t('soon.title')}
        description={t('soon.text')}
      />
    </Card>
  )
}
