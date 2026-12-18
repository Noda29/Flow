import {
  AlarmClock,
  AlertTriangle,
  Award,
  Bell,
  CircleCheck,
  ClipboardList,
  MessageCircle,
  MessageSquare,
  Undo2,
  Upload,
  type LucideIcon,
} from 'lucide-react'
import type { NotificationResponseType } from '@/api/generated/model'

export type NotificationStyle = { icon: LucideIcon; className: string }

/** Icon and colour per notification type; the Record type makes `tsc` fail when the backend adds a type. */
const STYLES: Record<NotificationResponseType, NotificationStyle> = {
  NEW_TASK: { icon: ClipboardList, className: 'bg-primary-soft text-primary' },
  WORK_SUBMITTED: { icon: Upload, className: 'bg-warning-soft text-accent-orange' },
  WORK_ACCEPTED: { icon: CircleCheck, className: 'bg-success-soft text-success' },
  WORK_RETURNED: { icon: Undo2, className: 'bg-warning-soft text-accent-orange' },
  HIGH_RISK: { icon: AlertTriangle, className: 'bg-danger-soft text-danger' },
  TASK_GRADED: { icon: Award, className: 'bg-success-soft text-success' },
  DEADLINE_SOON: { icon: AlarmClock, className: 'bg-danger-soft text-danger' },
  NEW_MESSAGE: { icon: MessageCircle, className: 'bg-primary-soft text-primary' },
  NEW_COMMENT: { icon: MessageSquare, className: 'bg-primary-soft text-primary' },
}

/** A neutral bell for a type this build does not know yet: a newer backend must never break the list. */
const FALLBACK: NotificationStyle = { icon: Bell, className: 'bg-surface-muted text-muted-foreground' }

export function notificationStyle(type: string | undefined): NotificationStyle {
  return (type && (STYLES as Record<string, NotificationStyle | undefined>)[type]) || FALLBACK
}
