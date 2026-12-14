import type { RiskResponseLevel } from '@/api/generated/model'
import type { Tone } from '@/lib/format'

export const RISK_LEVELS: Record<RiskResponseLevel, { label: string; tone: Tone }> = {
  LOW: { label: 'Низкий риск', tone: 'green' },
  MEDIUM: { label: 'Средний риск', tone: 'orange' },
  HIGH: { label: 'Высокий риск', tone: 'red' },
}
