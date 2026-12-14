import { useState } from 'react'
import { useCreateUser } from '@/api/generated/admin-users/admin-users'
import { useAdminGroups } from '@/api/generated/admin-groups/admin-groups'
import { CreateUserRequestRole } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import { Card, CardHeader } from '@/components/ui/card'
import { ROLE_LABELS, toRole } from '@/auth/roles'
import { FormError, FormSuccess, SelectField, TextField } from './admin-ui'
import { ALL } from './admin-utils'

type RoleValue = (typeof CreateUserRequestRole)[keyof typeof CreateUserRequestRole]

const roleOptions = Object.values(CreateUserRequestRole).map((r) => ({ value: r, label: ROLE_LABELS[toRole(r)!] }))

/** The backend has no «list users» endpoint, so this section only creates accounts. */
export function UsersSection() {
  const [email, setEmail] = useState('')
  const [fullName, setFullName] = useState('')
  const [password, setPassword] = useState('')
  const [role, setRole] = useState<RoleValue | ''>('')
  const [groupId, setGroupId] = useState('')
  const [department, setDepartment] = useState('')
  const groups = useAdminGroups(ALL, { query: { enabled: role === 'STUDENT' } })
  const create = useCreateUser()

  return (
    <Card>
      <CardHeader title="Новый пользователь" />
      <form
        className="grid gap-3 md:grid-cols-2"
        onSubmit={(e) => {
          e.preventDefault()
          if (!role) return
          create.mutate(
            {
              data: {
                email: email.trim(),
                fullName: fullName.trim(),
                password,
                role,
                groupId: role === 'STUDENT' && groupId ? Number(groupId) : undefined,
                department: role === 'TEACHER' && department.trim() ? department.trim() : undefined,
              },
            },
            {
              onSuccess: () => {
                setEmail('')
                setFullName('')
                setPassword('')
              },
            },
          )
        }}
      >
        <TextField label="ФИО" value={fullName} onValueChange={setFullName} required />
        <TextField label="Email" type="email" value={email} onValueChange={setEmail} required />
        <TextField label="Пароль" type="password" value={password} onValueChange={setPassword} required autoComplete="new-password" />
        <SelectField label="Роль" value={role} options={roleOptions} onValueChange={(v) => setRole(v as RoleValue | '')} required />
        {role === 'STUDENT' && (
          <SelectField
            label="Группа"
            value={groupId}
            onValueChange={setGroupId}
            options={(groups.data?.items ?? []).map((g) => ({ value: g.id!, label: g.code ?? '' }))}
            required
          />
        )}
        {role === 'TEACHER' && <TextField label="Кафедра" value={department} onValueChange={setDepartment} />}
        <div className="flex flex-col gap-3 md:col-span-2">
          <FormError error={create.error} />
          {create.isSuccess && (
            <FormSuccess>
              Пользователь создан, ID: {create.data.id} (он нужен для назначения куратором, преподавателем и начислений).
            </FormSuccess>
          )}
          <Button type="submit" disabled={create.isPending || !role} className="self-start">
            Создать пользователя
          </Button>
        </div>
      </form>
    </Card>
  )
}
