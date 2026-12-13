import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryState } from './states'

const base = { data: undefined as string[] | undefined, isPending: false, isError: false, refetch: vi.fn() }

describe('QueryState', () => {
  it('should_show_skeleton_when_query_is_pending', () => {
    render(<QueryState query={{ ...base, isPending: true }}>{() => 'content'}</QueryState>)
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
  })

  it('should_show_error_with_retry_when_query_failed', async () => {
    const refetch = vi.fn()
    render(<QueryState query={{ ...base, isError: true, refetch }}>{() => 'content'}</QueryState>)
    expect(screen.getByRole('alert')).toHaveTextContent('Не удалось загрузить данные')
    await userEvent.click(screen.getByRole('button', { name: 'Повторить' }))
    expect(refetch).toHaveBeenCalledOnce()
  })

  it('should_show_empty_state_when_data_is_empty', () => {
    render(
      <QueryState query={{ ...base, data: [] }} isEmpty={(d) => d.length === 0}>
        {() => 'content'}
      </QueryState>,
    )
    expect(screen.getByText('Здесь пока пусто')).toBeInTheDocument()
  })

  it('should_render_children_when_data_is_loaded', () => {
    render(<QueryState query={{ ...base, data: ['a', 'b'] }}>{(d) => d.join(',')}</QueryState>)
    expect(screen.getByText('a,b')).toBeInTheDocument()
  })
})
