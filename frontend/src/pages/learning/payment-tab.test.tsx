import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen } from '@testing-library/react'
import type { MyPaymentsResponse } from '@/api/generated/model'
import { PaymentTab } from './payment-tab'

let response: { data?: MyPaymentsResponse; isPending: boolean; isError: boolean } = { isPending: true, isError: false }
const mutate = vi.fn()
vi.mock('@/api/generated/payments/payments', () => ({
  useMyPayments: () => ({ ...response, refetch: vi.fn() }),
  usePay: () => ({ mutate, isPending: false, isError: false, isSuccess: false }),
  getMyPaymentsQueryKey: () => ['/api/payments/my'],
}))

const renderTab = () =>
  render(
    <QueryClientProvider client={new QueryClient()}>
      <PaymentTab />
    </QueryClientProvider>,
  )
const text = (el: HTMLElement) => el.textContent?.replace(/\s/g, ' ')

const withDebt: MyPaymentsResponse = {
  balance: { totalCharged: 48500, totalPaid: 10000, debt: 38500, currency: 'KGS' },
  entries: {
    items: [
      { id: 2, kind: 'PAYMENT', amount: 10000, currency: 'KGS', description: 'Оплата обучения', createdAt: '2026-12-14T08:00:00Z' },
      { id: 1, kind: 'CHARGE', amount: 48500, currency: 'KGS', description: 'Контракт', createdAt: '2026-12-01T08:00:00Z' },
    ],
  },
}

describe('PaymentTab', () => {
  beforeEach(() => mutate.mockClear())

  it('should_show_retry_when_request_failed', () => {
    response = { isPending: false, isError: true }
    renderTab()
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_show_balance_and_journal_when_student_has_debt', () => {
    response = { isPending: false, isError: false, data: withDebt }
    renderTab()
    expect(text(screen.getByText('К оплате').parentElement!)).toContain('38 500 сом')
    expect(screen.getByText('Контракт')).toBeInTheDocument()
    expect(screen.getByText('Оплата обучения')).toBeInTheDocument()
  })

  it('should_send_partial_amount_when_pay_is_clicked', () => {
    response = { isPending: false, isError: false, data: withDebt }
    renderTab()
    fireEvent.change(screen.getByRole('textbox', { name: 'Сумма' }), { target: { value: '1500,5' } })
    fireEvent.click(screen.getByRole('button', { name: 'Оплатить' }))
    expect(mutate).toHaveBeenCalledWith({ data: { amount: 1500.5 } })
  })

  it('should_disable_pay_when_amount_exceeds_debt', () => {
    response = { isPending: false, isError: false, data: withDebt }
    renderTab()
    fireEvent.change(screen.getByRole('textbox', { name: 'Сумма' }), { target: { value: '99999' } })
    expect(screen.getByRole('button', { name: 'Оплатить' })).toBeDisabled()
  })

  it('should_hide_pay_form_and_show_empty_journal_when_nothing_is_charged', () => {
    response = {
      isPending: false,
      isError: false,
      data: { balance: { totalCharged: 0, totalPaid: 0, debt: 0, currency: 'KGS' }, entries: { items: [] } },
    }
    renderTab()
    expect(screen.queryByRole('button', { name: 'Оплатить' })).not.toBeInTheDocument()
    expect(screen.getByText('Долга нет')).toBeInTheDocument()
    expect(screen.getByText('Начислений пока нет')).toBeInTheDocument()
  })
})
