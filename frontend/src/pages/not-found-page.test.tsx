import { fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { NotFoundPage } from './not-found-page'

const renderAt = (path: string) =>
  render(
    <MemoryRouter initialEntries={['/', path]} initialIndex={1}>
      <Routes>
        <Route path="/" element={<p>Главная страница</p>} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </MemoryRouter>,
  )

describe('NotFoundPage', () => {
  it('should_show_404_and_requested_address_when_route_is_unknown', () => {
    renderAt('/no-such-page')
    expect(screen.getByRole('heading', { name: 'Страница не найдена' })).toBeInTheDocument()
    expect(screen.getByText('404')).toBeInTheDocument()
    expect(screen.getByText('/no-such-page')).toBeInTheDocument()
  })

  it('should_open_dashboard_when_home_link_is_clicked', () => {
    renderAt('/old/link')
    fireEvent.click(screen.getByRole('link', { name: 'На главную' }))
    expect(screen.getByText('Главная страница')).toBeInTheDocument()
  })

  it('should_go_back_when_back_button_is_clicked', () => {
    renderAt('/old/link')
    fireEvent.click(screen.getByRole('button', { name: 'Назад' }))
    expect(screen.getByText('Главная страница')).toBeInTheDocument()
  })
})
