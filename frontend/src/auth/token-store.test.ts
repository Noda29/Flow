import { tokenStore } from './token-store'

describe('tokenStore', () => {
  beforeEach(() => tokenStore.clearSilently())

  it('should_keep_token_in_localStorage_when_remember_me_is_checked', () => {
    tokenStore.set('jwt-1', true)
    expect(localStorage.getItem('flow.token')).toBe('jwt-1')
    expect(sessionStorage.getItem('flow.token')).toBeNull()
  })

  it('should_keep_token_only_for_the_tab_when_remember_me_is_off', () => {
    tokenStore.set('jwt-2', false)
    expect(sessionStorage.getItem('flow.token')).toBe('jwt-2')
    expect(localStorage.getItem('flow.token')).toBeNull()
  })

  it('should_notify_subscribers_when_token_is_cleared', () => {
    const listener = vi.fn()
    const unsubscribe = tokenStore.subscribe(listener)
    tokenStore.set('jwt-3', true)
    tokenStore.clear()
    expect(listener).toHaveBeenCalledTimes(2)
    expect(tokenStore.get()).toBeNull()
    unsubscribe()
  })
})
