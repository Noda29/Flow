import { useState } from 'react'
import { useCreatePaymentCharge } from '@/api/generated/admin-payments/admin-payments'
import { Button } from '@/components/ui/button'
import { Card, CardHeader } from '@/components/ui/card'
import { FormError, FormSuccess, TextField } from './admin-ui'
import { useI18n } from '@/i18n/use-i18n'

/** Charges a student for tuition (shows up in the student's «Оплата» tab). */
export function PaymentsSection() {
  const { t } = useI18n()
  const [studentId, setStudentId] = useState('')
  const [amount, setAmount] = useState('')
  const [description, setDescription] = useState('')
  const charge = useCreatePaymentCharge()

  return (
    <Card>
      <CardHeader title={t('admin.payments.title')} />
      <form
        className="grid gap-3 md:grid-cols-2"
        onSubmit={(e) => {
          e.preventDefault()
          charge.mutate(
            { data: { studentId: Number(studentId), amount: Number(amount.replace(',', '.')), description: description.trim() } },
            { onSuccess: () => { setAmount(''); setDescription('') } },
          )
        }}
      >
        <TextField label={t('admin.payments.studentId')} type="number" min={1} value={studentId} onValueChange={setStudentId} required />
        <TextField label={t('admin.payments.amount')} inputMode="decimal" value={amount} onValueChange={setAmount} required />
        <TextField label={t('admin.payments.description')} value={description} onValueChange={setDescription} className="md:col-span-2" required />
        <div className="flex flex-col gap-3 md:col-span-2">
          <FormError error={charge.error} />
          {charge.isSuccess && <FormSuccess>{t('admin.payments.created')}</FormSuccess>}
          <Button type="submit" disabled={charge.isPending || !studentId || !amount || !description.trim()} className="self-start">
            {t('admin.payments.charge')}
          </Button>
        </div>
      </form>
    </Card>
  )
}
