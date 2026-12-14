/**
 * Where the JWT lives. «Запомнить меня» → localStorage (survives closing the browser),
 * otherwise sessionStorage (gone with the tab). Subscribers are notified on every change,
 * so the React auth context re-renders when the token is cleared by a 401.
 */
const KEY = 'flow.token'

type Listener = () => void
const listeners = new Set<Listener>()

export const tokenStore = {
  get(): string | null {
    return sessionStorage.getItem(KEY) ?? localStorage.getItem(KEY)
  },
  set(token: string, remember: boolean) {
    this.clearSilently()
    ;(remember ? localStorage : sessionStorage).setItem(KEY, token)
    listeners.forEach((l) => l())
  },
  clear() {
    this.clearSilently()
    listeners.forEach((l) => l())
  },
  clearSilently() {
    sessionStorage.removeItem(KEY)
    localStorage.removeItem(KEY)
  },
  subscribe(listener: Listener): () => void {
    listeners.add(listener)
    return () => listeners.delete(listener)
  },
}
