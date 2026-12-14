import { useState } from 'react'
import { useCreatePaymentCharge } from '@/api/generated/admin-payments/admin-payments'
import { Button } from '@/components/ui/button'
import { Card, CardHeader } from '@/components/ui/card'
import { FormError, FormSuccess, TextField } from './admin-ui'

/** Charges a student for tuition (shows up in the student's «Оплата» tab). */
export function PaymentsSection() {
  const [studentId, setStudentId] = useState('')
  const [amount, setAmount] = useState('')
  const [description, setDescription] = useState('')
  const charge = useCreatePaymentCharge()

  return (
    <Card>
      <CardHeader title="Начисление студенту" />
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
        <TextField label="ID студента" type="number" min={1} value={studentId} onValueChange={setStudentId} required />
        <TextField label="Сумма, сом" inputMode="decimal" value={amount} onValueChange={setAmount} required />
        <TextField label="Описание" value={description} onValueChange={setDescription} className="md:col-span-2" required />
        <div className="flex flex-col gap-3 md:col-span-2">
          <FormError error={charge.error} />
          {charge.isSuccess && <FormSuccess>Начисление создано</FormSuccess>}
          <Button type="submit" disabled={charge.isPending || !studentId || !amount || !description.trim()} className="self-start">
            Начислить
          </Button>
        </div>
      </form>
    </Card>
  )
}
