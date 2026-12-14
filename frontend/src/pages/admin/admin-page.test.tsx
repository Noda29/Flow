import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen } from '@testing-library/react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { RequireRole } from '@/auth/require-auth'
import { ACCESS, type Role } from '@/auth/roles'
import { AuthContext, type AuthState } from '@/auth/use-auth'
import { AdminPage } from './admin-page'

vi.mock('@/api/generated/admin-groups/admin-groups', () => ({
  useAdminGroups: () => ({ isPending: false, isError: false, data: { items: [] }, refetch: vi.fn() }),
  getAdminGroupsQueryKey: () => ['/api/admin/groups'],
  useCreateGroup: () => ({ mutate: vi.fn(), isPending: false }),
  useRename: () => ({ mutate: vi.fn() }),
  useDeleteGroup: () => ({ mutate: vi.fn() }),
  useAssignCurator: () => ({ mutate: vi.fn() }),
  useRemoveCurator: () => ({ mutate: vi.fn() }),
}))
vi.mock('@/api/generated/admin-users/admin-users', () => ({
  useCreateUser: () => ({ mutate: vi.fn(), isPending: false }),
}))

function renderAs(role: Role | undefined) {
  const auth = { role } as AuthState
  const router = createMemoryRouter(
    [
      { path: '/', element: <p>Главная</p> },
      {
        path: '/admin/:tab?',
        element: (
          <RequireRole roles={ACCESS.admin}>
            <AdminPage />
          </RequireRole>
        ),
      },
    ],
    { initialEntries: ['/admin'] },
  )
  return render(
    <AuthContext.Provider value={auth}>
      <QueryClientProvider client={new QueryClient()}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </AuthContext.Provider>,
  )
}

describe('admin section role gate', () => {
  it('should_show_admin_page_when_role_is_admin', () => {
    renderAs('ADMIN')
    expect(screen.getByRole('heading', { level: 1, name: 'Пользователи' })).toBeInTheDocument()
  })

  it.each<Role | undefined>(['STUDENT', 'TEACHER', 'CURATOR', undefined])('should_redirect_home_when_role_is_%s', (role) => {
    renderAs(role)
    expect(screen.getByText('Главная')).toBeInTheDocument()
    expect(screen.queryByText('Пользователи')).not.toBeInTheDocument()
  })

  it('should_switch_section_when_tab_is_clicked', () => {
    renderAs('ADMIN')
    fireEvent.click(screen.getByRole('link', { name: 'Группы' }))
    expect(screen.getByRole('heading', { level: 1, name: 'Группы' })).toBeInTheDocument()
  })
})
