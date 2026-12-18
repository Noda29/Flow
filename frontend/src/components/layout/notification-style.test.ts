import { AlarmClock, Award, Bell, MessageCircle, MessageSquare } from 'lucide-react'
import { notificationStyle } from './notification-style'

describe('notificationStyle', () => {
  it('should_give_own_icon_when_type_is_one_of_the_new_triggers', () => {
    expect(notificationStyle('TASK_GRADED').icon).toBe(Award)
    expect(notificationStyle('DEADLINE_SOON').icon).toBe(AlarmClock)
    expect(notificationStyle('NEW_MESSAGE').icon).toBe(MessageCircle)
    expect(notificationStyle('NEW_COMMENT').icon).toBe(MessageSquare)
  })

  it('should_fall_back_to_bell_when_type_is_unknown_or_missing', () => {
    expect(notificationStyle('SOMETHING_NEW').icon).toBe(Bell)
    expect(notificationStyle(undefined).icon).toBe(Bell)
  })
})
