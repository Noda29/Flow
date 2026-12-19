import { Pencil, Trash2 } from 'lucide-react'
import { useState } from 'react'
import {
  getListRoomsQueryKey,
  getListSubjectsQueryKey,
  useCreateRoom,
  useCreateSubject,
  useDeleteRoom,
  useDeleteSubject,
  useListRooms,
  useListSubjects,
  useRenameSubject,
  useUpdateRoom,
} from '@/api/generated/admin-catalog/admin-catalog'
import { EmptyState, QueryState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { Card, CardHeader } from '@/components/ui/card'
import { FormError, TextField } from './admin-ui'
import { ALL, confirmDelete, useInvalidate } from './admin-utils'
import { useI18n } from '@/i18n/use-i18n'

export function SubjectsSection() {
  const { t } = useI18n()
  const query = useListSubjects(ALL)
  const invalidate = useInvalidate()
  const refresh = () => invalidate(getListSubjectsQueryKey())
  const [name, setName] = useState('')
  const create = useCreateSubject()
  const [editId, setEditId] = useState<number>()
  const [editName, setEditName] = useState('')
  const rename = useRenameSubject()
  const remove = useDeleteSubject()

  return (
    <div className="flex flex-col gap-5">
      <Card>
        <CardHeader title={t('admin.subjects.new')} />
        <form
          className="flex flex-col gap-3"
          onSubmit={(e) => {
            e.preventDefault()
            create.mutate({ data: { name: name.trim() } }, { onSuccess: () => { setName(''); refresh() } })
          }}
        >
          <TextField label={t('admin.subjects.name')} value={name} onValueChange={setName} required />
          <FormError error={create.error} />
          <Button type="submit" disabled={create.isPending || !name.trim()} className="self-start">
            {t('admin.subjects.create')}
          </Button>
        </form>
      </Card>
      <Card>
        <CardHeader title={t('admin.subjects.title')} />
        <FormError error={rename.error ?? remove.error} />
        <QueryState query={query} isEmpty={(d) => !d.items?.length} empty={<EmptyState title={t('admin.subjects.empty')} />}>
          {(d) => (
            <ul className="flex flex-col divide-y divide-border">
              {d.items?.map((s) => (
                <li key={s.id} className="flex items-center gap-2 py-3">
                  {editId === s.id ? (
                    <form
                      className="flex flex-1 items-end gap-2"
                      onSubmit={(e) => {
                        e.preventDefault()
                        rename.mutate(
                          { subjectId: s.id!, data: { name: editName.trim() } },
                          { onSuccess: () => { setEditId(undefined); refresh() } },
                        )
                      }}
                    >
                      <TextField label={t('admin.name')} value={editName} onValueChange={setEditName} className="flex-1" required />
                      <Button type="submit" size="sm">{t('action.save')}</Button>
                    </form>
                  ) : (
                    <>
                      <span className="flex-1 font-medium">{s.name}</span>
                      <Button variant="ghost" size="icon" aria-label={t('admin.subjects.rename', { name: s.name ?? '' })} onClick={() => { setEditId(s.id); setEditName(s.name ?? '') }}>
                        <Pencil className="size-4" />
                      </Button>
                      <Button
                        variant="ghost"
                        size="icon"
                        aria-label={t('admin.subjects.delete', { name: s.name ?? '' })}
                        onClick={() => confirmDelete(t('admin.subjects.what', { name: s.name ?? '' })) && remove.mutate({ subjectId: s.id! }, { onSuccess: refresh })}
                      >
                        <Trash2 className="size-4" />
                      </Button>
                    </>
                  )}
                </li>
              ))}
            </ul>
          )}
        </QueryState>
      </Card>
    </div>
  )
}

export function RoomsSection() {
  const { t } = useI18n()
  const query = useListRooms(ALL)
  const invalidate = useInvalidate()
  const refresh = () => invalidate(getListRoomsQueryKey())
  const [code, setCode] = useState('')
  const [capacity, setCapacity] = useState('')
  const create = useCreateRoom()
  const [editId, setEditId] = useState<number>()
  const [editCode, setEditCode] = useState('')
  const [editCapacity, setEditCapacity] = useState('')
  const update = useUpdateRoom()
  const remove = useDeleteRoom()

  return (
    <div className="flex flex-col gap-5">
      <Card>
        <CardHeader title={t('admin.rooms.new')} />
        <form
          className="grid gap-3 md:grid-cols-2"
          onSubmit={(e) => {
            e.preventDefault()
            create.mutate(
              { data: { code: code.trim(), capacity: capacity ? Number(capacity) : undefined } },
              { onSuccess: () => { setCode(''); setCapacity(''); refresh() } },
            )
          }}
        >
          <TextField label={t('admin.rooms.code')} value={code} onValueChange={setCode} required />
          <TextField label={t('admin.rooms.capacity')} type="number" min={1} value={capacity} onValueChange={setCapacity} />
          <div className="flex flex-col gap-3 md:col-span-2">
            <FormError error={create.error} />
            <Button type="submit" disabled={create.isPending || !code.trim()} className="self-start">
              {t('admin.rooms.create')}
            </Button>
          </div>
        </form>
      </Card>
      <Card>
        <CardHeader title={t('admin.rooms.title')} />
        <FormError error={update.error ?? remove.error} />
        <QueryState query={query} isEmpty={(d) => !d.items?.length} empty={<EmptyState title={t('admin.rooms.empty')} />}>
          {(d) => (
            <ul className="flex flex-col divide-y divide-border">
              {d.items?.map((r) => (
                <li key={r.id} className="flex items-center gap-2 py-3">
                  {editId === r.id ? (
                    <form
                      className="flex flex-1 flex-wrap items-end gap-2"
                      onSubmit={(e) => {
                        e.preventDefault()
                        update.mutate(
                          { roomId: r.id!, data: { code: editCode.trim(), capacity: editCapacity ? Number(editCapacity) : undefined } },
                          { onSuccess: () => { setEditId(undefined); refresh() } },
                        )
                      }}
                    >
                      <TextField label={t('admin.rooms.number')} value={editCode} onValueChange={setEditCode} required />
                      <TextField label={t('admin.rooms.capacity')} type="number" min={1} value={editCapacity} onValueChange={setEditCapacity} />
                      <Button type="submit" size="sm" className="mb-2">{t('action.save')}</Button>
                    </form>
                  ) : (
                    <>
                      <span className="flex-1 font-medium">{r.code}</span>
                      <span className="text-sm text-muted-foreground">{r.capacity ? t('admin.rooms.seats', { n: r.capacity }) : t('admin.rooms.noCapacity')}</span>
                      <Button variant="ghost" size="icon" aria-label={t('admin.rooms.edit', { name: r.code ?? '' })} onClick={() => { setEditId(r.id); setEditCode(r.code ?? ''); setEditCapacity(r.capacity ? String(r.capacity) : '') }}>
                        <Pencil className="size-4" />
                      </Button>
                      <Button
                        variant="ghost"
                        size="icon"
                        aria-label={t('admin.rooms.delete', { name: r.code ?? '' })}
                        onClick={() => confirmDelete(t('admin.rooms.what', { name: r.code ?? '' })) && remove.mutate({ roomId: r.id! }, { onSuccess: refresh })}
                      >
                        <Trash2 className="size-4" />
                      </Button>
                    </>
                  )}
                </li>
              ))}
            </ul>
          )}
        </QueryState>
      </Card>
    </div>
  )
}
