import type { RadarStudentResponseRiskStatus, RiskResponseLevel } from '@/api/generated/model'
import type { MessageKey } from '@/i18n/messages'
import { tr } from '@/i18n/use-i18n'
import type { Tone } from '@/lib/format'

/** `{ label, tone }` whose label is translated when read, so it follows the language switcher. */
function level(key: MessageKey, tone: Tone): { label: string; tone: Tone } {
  return {
    get label() {
      return tr(key)
    },
    tone,
  }
}

export const RISK_LEVELS: Record<RiskResponseLevel, { label: string; tone: Tone }> = {
  LOW: level('risk.LOW', 'green'),
  MEDIUM: level('risk.MEDIUM', 'orange'),
  HIGH: level('risk.HIGH', 'red'),
}

/** Statuses of the curator's «Радар рисков», most urgent first. */
export const RADAR_STATUSES: Record<RadarStudentResponseRiskStatus, { label: string; tone: Tone }> = {
  CRITICAL: level('radar.CRITICAL', 'red'),
  ATTENTION: level('radar.ATTENTION', 'orange'),
  OK: level('radar.OK', 'green'),
}
