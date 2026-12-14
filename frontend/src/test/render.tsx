import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import type { ReactElement } from 'react'
import { MemoryRouter } from 'react-router'

/** Screens call useQueryClient() for cache invalidation, so tests need a provider even with mocked hooks. */
export function renderScreen(ui: ReactElement) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter>{ui}</MemoryRouter>
    </QueryClientProvider>,
  )
}

/** A TanStack Query result in the given state, with just the fields the screens read. */
export function queryResult<T>(state: { data?: T; isPending?: boolean; isError?: boolean }) {
  return { data: state.data, isPending: state.isPending ?? false, isError: state.isError ?? false, refetch: vi.fn() }
}

/** An idle mutation result. */
export function mutationResult(overrides: Record<string, unknown> = {}) {
  return { mutate: vi.fn(), isPending: false, isError: false, data: undefined, ...overrides }
}
