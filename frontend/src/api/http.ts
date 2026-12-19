import axios, { type AxiosRequestConfig } from 'axios'
import { tokenStore } from '@/auth/token-store'
import { tr } from '@/i18n/use-i18n'

/**
 * The single HTTP entry point of the SPA. Every generated hook (orval) calls `http`,
 * so the JWT header and the 401 handling live in one place instead of in every screen.
 * Relative URLs only: Vite proxies /api in dev, Spring Boot serves the SPA in prod.
 */
export const axiosInstance = axios.create({ baseURL: '' })

axiosInstance.interceptors.request.use((config) => {
  const token = tokenStore.get()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

axiosInstance.interceptors.response.use(
  (response) => response,
  (error) => {
    // Expired or forged token: forget it, the router then sends the user to /login.
    if (axios.isAxiosError(error) && error.response?.status === 401) tokenStore.clear()
    return Promise.reject(error)
  },
)

export const http = <T>(config: AxiosRequestConfig, options?: AxiosRequestConfig): Promise<T> =>
  axiosInstance({ ...config, ...options }).then(({ data }) => data)

export type ErrorType<E> = import('axios').AxiosError<E>
export type BodyType<B> = B

/** Text of an RFC 7807 ProblemDetail returned by the backend, for showing in forms. */
export function problemMessage(error: unknown, fallback = tr('state.genericError')): string {
  if (axios.isAxiosError(error)) {
    const body = error.response?.data as { detail?: string; title?: string } | undefined
    return body?.detail ?? body?.title ?? fallback
  }
  return fallback
}
