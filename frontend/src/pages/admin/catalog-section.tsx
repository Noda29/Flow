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

export function SubjectsSection() {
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
        <CardHeader title="Новый предмет" />
        <form
          className="flex flex-col gap-3"
          onSubmit={(e) => {
            e.preventDefault()
            create.mutate({ data: { name: name.trim() } }, { onSuccess: () => { setName(''); refresh() } })
          }}
        >
          <TextField label="Название предмета" value={name} onValueChange={setName} required />
          <FormError error={create.error} />
          <Button type="submit" disabled={create.isPending || !name.trim()} className="self-start">
            Создать предмет
          </Button>
        </form>
      </Card>
      <Card>
        <CardHeader title="Предметы" />
        <FormError error={rename.error ?? remove.error} />
        <QueryState query={query} isEmpty={(d) => !d.items?.length} empty={<EmptyState title="Предметов пока нет" />}>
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
                      <TextField label="Название" value={editName} onValueChange={setEditName} className="flex-1" required />
                      <Button type="submit" size="sm">Сохранить</Button>
                    </form>
                  ) : (
                    <>
                      <span className="flex-1 font-medium">{s.name}</span>
                      <Button variant="ghost" size="icon" aria-label={`Переименовать ${s.name}`} onClick={() => { setEditId(s.id); setEditName(s.name ?? '') }}>
                        <Pencil className="size-4" />
                      </Button>
                      <Button
                        variant="ghost"
                        size="icon"
                        aria-label={`Удалить ${s.name}`}
                        onClick={() => confirmDelete(`предмет «${s.name}»`) && remove.mutate({ subjectId: s.id! }, { onSuccess: refresh })}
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
        <CardHeader title="Новая аудитория" />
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
          <TextField label="Номер аудитории" value={code} onValueChange={setCode} required />
          <TextField label="Вместимость" type="number" min={1} value={capacity} onValueChange={setCapacity} />
          <div className="flex flex-col gap-3 md:col-span-2">
            <FormError error={create.error} />
            <Button type="submit" disabled={create.isPending || !code.trim()} className="self-start">
              Создать аудиторию
            </Button>
          </div>
        </form>
      </Card>
      <Card>
        <CardHeader title="Аудитории" />
        <FormError error={update.error ?? remove.error} />
        <QueryState query={query} isEmpty={(d) => !d.items?.length} empty={<EmptyState title="Аудиторий пока нет" />}>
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
                      <TextField label="Номер" value={editCode} onValueChange={setEditCode} required />
                      <TextField label="Вместимость" type="number" min={1} value={editCapacity} onValueChange={setEditCapacity} />
                      <Button type="submit" size="sm" className="mb-2">Сохранить</Button>
                    </form>
                  ) : (
                    <>
                      <span className="flex-1 font-medium">{r.code}</span>
                      <span className="text-sm text-muted-foreground">{r.capacity ? `${r.capacity} мест` : 'вместимость не указана'}</span>
                      <Button variant="ghost" size="icon" aria-label={`Изменить ${r.code}`} onClick={() => { setEditId(r.id); setEditCode(r.code ?? ''); setEditCapacity(r.capacity ? String(r.capacity) : '') }}>
                        <Pencil className="size-4" />
                      </Button>
                      <Button
                        variant="ghost"
                        size="icon"
                        aria-label={`Удалить ${r.code}`}
                        onClick={() => confirmDelete(`аудиторию ${r.code}`) && remove.mutate({ roomId: r.id! }, { onSuccess: refresh })}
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
