import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { AuthProvider } from '@/auth/auth-context'
import { RequireAuth } from '@/auth/require-auth'
import { tokenStore } from '@/auth/token-store'
import { LoginPage } from './login-page'

// The generated API functions are replaced: tests run without a backend.
const login = vi.fn()
vi.mock('@/api/generated/auth/auth', async () => {
  const { useMutation } = await import('@tanstack/react-query')
  return {
    useLogin: (options?: { mutation?: { onSuccess?: (res: unknown) => void } }) =>
      useMutation({ mutationFn: (vars: { data: unknown }) => login(vars.data), onSuccess: options?.mutation?.onSuccess }),
  }
})
vi.mock('@/api/generated/users/users', () => ({
  useMe: ({ query }: { query: { enabled: boolean } }) => ({
    data: query.enabled ? { id: 1, fullName: 'Гузеля К.', role: 'STUDENT' } : undefined,
    isPending: !query.enabled,
    isError: false,
    refetch: vi.fn(),
  }),
}))

function renderApp(initialPath: string) {
  const router = createMemoryRouter(
    [
      { path: '/login', element: <LoginPage /> },
      { element: <RequireAuth />, children: [{ path: '/', element: <p>Главная</p> }] },
    ],
    { initialEntries: [initialPath] },
  )
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { mutations: { retry: false } } })}>
      <AuthProvider>
        <RouterProvider router={router} />
      </AuthProvider>
    </QueryClientProvider>,
  )
}

describe('LoginPage', () => {
  beforeEach(() => {
    tokenStore.clearSilently()
    login.mockReset()
  })

  it('should_redirect_to_login_when_user_is_not_signed_in', async () => {
    renderApp('/')
    expect(await screen.findByRole('heading', { name: 'С возвращением!' })).toBeInTheDocument()
  })

  it('should_store_token_and_open_dashboard_when_credentials_are_valid', async () => {
    login.mockResolvedValue({ accessToken: 'jwt-token', user: { role: 'STUDENT' } })
    renderApp('/login')

    await userEvent.type(screen.getByLabelText('Логин'), 'student@flow.local')
    await userEvent.type(screen.getByLabelText('Пароль'), 'secret-pass')
    await userEvent.click(screen.getByRole('button', { name: /Войти в Flow/ }))

    expect(await screen.findByText('Главная')).toBeInTheDocument()
    expect(login).toHaveBeenCalledWith({ email: 'student@flow.local', password: 'secret-pass', rememberMe: true })
    expect(localStorage.getItem('flow.token')).toBe('jwt-token')
  })

  it('should_show_message_when_password_is_wrong', async () => {
    const { AxiosError } = await import('axios')
    login.mockRejectedValue(
      new AxiosError('Unauthorized', '401', undefined, undefined, {
        status: 401,
        data: {},
      } as never),
    )
    renderApp('/login')

    await userEvent.type(screen.getByLabelText('Логин'), 'student@flow.local')
    await userEvent.type(screen.getByLabelText('Пароль'), 'wrong')
    await userEvent.click(screen.getByRole('button', { name: /Войти в Flow/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Неверный логин или пароль')
    expect(tokenStore.get()).toBeNull()
  })
})
