import { useState, type FormEvent } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { ArrowDownLeft, ArrowUpRight, Receipt, Wallet } from 'lucide-react'
import type { BalanceResponse, PaymentEntryResponse } from '@/api/generated/model'
import { getMyPaymentsQueryKey, useMyPayments, usePay } from '@/api/generated/payments/payments'
import { problemMessage } from '@/api/http'
import { EmptyState, QueryState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { formatDayMonth, formatMoney } from '@/lib/format'
import { cn } from '@/lib/utils'

const PAGE = { page: 0, size: 20 }

/** «Оплата»: balance, a simulated payment (one backend transaction) and the charge/payment journal. */
export function PaymentTab() {
  const query = useMyPayments(PAGE)

  return (
    <section className="flex flex-col gap-4">
      <h1 className="text-2xl font-bold">Оплата</h1>
      <QueryState query={query}>
        {({ balance, entries }) => (
          <>
            <BalanceCards balance={balance} />
            {(balance?.debt ?? 0) > 0 && <PayForm balance={balance!} />}
            <h2 className="mt-2 font-semibold">Журнал</h2>
            {entries?.items?.length ? (
              <ul className="flex flex-col gap-2">
                {entries.items.map((e) => (
                  <EntryRow key={e.id} entry={e} />
                ))}
              </ul>
            ) : (
              <EmptyState icon={<Receipt className="size-6" />} title="Начислений пока нет" />
            )}
          </>
        )}
      </QueryState>
      <p className="text-xs text-muted-foreground">Оплата учебная: деньги не списываются, запись только появляется в журнале.</p>
    </section>
  )
}

function BalanceCards({ balance }: { balance: BalanceResponse | undefined }) {
  const currency = balance?.currency
  const debt = balance?.debt ?? 0
  const cards = [
    { label: 'Начислено', value: balance?.totalCharged, className: 'bg-surface-muted' },
    { label: 'Оплачено', value: balance?.totalPaid, className: 'bg-success-soft text-success' },
    {
      label: debt > 0 ? 'К оплате' : 'Долга нет',
      value: debt,
      className: debt > 0 ? 'bg-danger-soft text-danger' : 'bg-success-soft text-success',
    },
  ]
  return (
    <div className="grid gap-3 sm:grid-cols-3">
      {cards.map((c) => (
        <div key={c.label} className={cn('rounded-card p-4', c.className)}>
          <p className="text-sm font-medium opacity-80">{c.label}</p>
          <p className="text-xl font-bold">{formatMoney(c.value, currency)}</p>
        </div>
      ))}
    </div>
  )
}

function PayForm({ balance }: { balance: BalanceResponse }) {
  const queryClient = useQueryClient()
  const debt = balance.debt ?? 0
  const [amount, setAmount] = useState(String(debt))
  const pay = usePay({
    mutation: { onSuccess: () => queryClient.invalidateQueries({ queryKey: getMyPaymentsQueryKey(PAGE) }) },
  })
  const value = Number(amount.replace(',', '.'))
  const invalid = !(value > 0) || value > debt

  function submit(event: FormEvent) {
    event.preventDefault()
    if (!invalid) pay.mutate({ data: { amount: value } })
  }

  return (
    <form onSubmit={submit} aria-label="Оплатить" className="flex flex-col gap-2 rounded-card bg-surface-muted p-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
        <Input
          aria-label="Сумма"
          inputMode="decimal"
          icon={<Wallet className="size-5" />}
          value={amount}
          onChange={(e) => setAmount(e.target.value)}
          className="sm:max-w-60"
        />
        <Button type="submit" disabled={invalid || pay.isPending}>
          Оплатить
        </Button>
        <span className="text-sm text-muted-foreground">Можно частично, не больше {formatMoney(debt, balance.currency)}</span>
      </div>
      {pay.isSuccess && <p className="text-sm text-success">Оплата прошла</p>}
      {pay.isError && (
        <p role="alert" className="text-sm text-danger">
          {problemMessage(pay.error, 'Оплата не прошла')}
        </p>
      )}
    </form>
  )
}

function EntryRow({ entry }: { entry: PaymentEntryResponse }) {
  const isPayment = entry.kind === 'PAYMENT'
  const Icon = isPayment ? ArrowDownLeft : ArrowUpRight
  return (
    <li className="flex items-center gap-3 rounded-card bg-surface p-3 shadow-sm">
      <span
        className={cn(
          'grid size-10 shrink-0 place-items-center rounded-control',
          isPayment ? 'bg-success-soft text-success' : 'bg-primary-soft text-primary',
        )}
      >
        <Icon className="size-5" aria-hidden />
      </span>
      <div className="min-w-0 flex-1">
        <p className="font-medium break-words">{entry.description || (isPayment ? 'Оплата' : 'Начисление')}</p>
        <p className="text-xs text-muted-foreground">{formatDayMonth(entry.createdAt)}</p>
      </div>
      <span className={cn('font-semibold whitespace-nowrap', isPayment && 'text-success')}>
        {formatMoney(entry.amount, entry.currency)}
      </span>
    </li>
  )
}
