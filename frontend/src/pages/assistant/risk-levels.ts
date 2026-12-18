import type { RadarStudentResponseRiskStatus, RiskResponseLevel } from '@/api/generated/model'
import type { Tone } from '@/lib/format'

export const RISK_LEVELS: Record<RiskResponseLevel, { label: string; tone: Tone }> = {
  LOW: { label: 'Низкий риск', tone: 'green' },
  MEDIUM: { label: 'Средний риск', tone: 'orange' },
  HIGH: { label: 'Высокий риск', tone: 'red' },
}

/** Statuses of the curator's «Радар рисков», most urgent first. */
export const RADAR_STATUSES: Record<RadarStudentResponseRiskStatus, { label: string; tone: Tone }> = {
  CRITICAL: { label: 'Критично', tone: 'red' },
  ATTENTION: { label: 'Внимание', tone: 'orange' },
  OK: { label: 'Норма', tone: 'green' },
}
