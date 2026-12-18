import { useQueryClient } from '@tanstack/react-query'
import { ChevronLeft, ChevronRight, Pencil, Plus, Trash2 } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import type { CalendarItemResponse } from '@/api/generated/model'
import {
  getItemsQueryKey,
  getUpcomingQueryKey,
  useCreateEvent,
  useDeleteEvent,
  useItems,
  useUpcoming,
  useUpdateEvent,
} from '@/api/generated/calendar/calendar'
import { ExportIcsButton } from '@/components/export-ics-button'
import { CONTROL_CLASS, FormField } from '@/components/form-field'
import { EmptyState, QueryState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardHeader } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { EVENT_SUBTYPE_LABELS, formatDayMonth, formatTime, formatTimeRange, toIsoDate } from '@/lib/format'
import { groupByDay, itemTone, monthRange } from './calendar-helpers'

const monthTitle = new Intl.DateTimeFormat('ru-RU', { month: 'long', year: 'numeric' })
const dayTitle = new Intl.DateTimeFormat('ru-RU', { day: 'numeric', month: 'long', weekday: 'short' })

/** yyyy-mm-ddThh:mm for <input type="datetime-local"> from an ISO instant. */
function toLocalInput(iso: string | undefined): string {
  if (!iso) return ''
  const d = new Date(iso)
  return `${toIsoDate(d)}T${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

type Editing = { mode: 'new' } | { mode: 'edit'; item: CalendarItemResponse } | null

export function CalendarPage() {
  const [month, setMonth] = useState(() => new Date())
  const [editing, setEditing] = useState<Editing>(null)
  const range = monthRange(month)
  const query = useItems(range)
  const shift = (delta: number) => setMonth((m) => new Date(m.getFullYear(), m.getMonth() + delta, 1))

  return (
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_20rem] [&>*]:min-w-0">
      <Card className="flex flex-col gap-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h1 className="text-2xl font-bold">Календарь</h1>
          <div className="flex flex-wrap items-start gap-2">
            <ExportIcsButton />
            <Button size="sm" onClick={() => setEditing({ mode: 'new' })}>
              <Plus className="size-4" /> Новое событие
            </Button>
          </div>
        </div>

        <div className="flex items-center justify-between gap-2">
          <Button variant="outline" size="icon" aria-label="Предыдущий месяц" onClick={() => shift(-1)}>
            <ChevronLeft className="size-4" />
          </Button>
          <h2 className="text-lg font-semibold first-letter:uppercase" aria-live="polite">
            {monthTitle.format(month)}
          </h2>
          <Button variant="outline" size="icon" aria-label="Следующий месяц" onClick={() => shift(1)}>
            <ChevronRight className="size-4" />
          </Button>
        </div>

        {editing && <EventForm key={editing.mode === 'edit' ? editing.item.sourceId : 'new'} editing={editing} onDone={() => setEditing(null)} />}

        <QueryState
          query={query}
          isEmpty={(items) => items.length === 0}
          empty={<EmptyState title="В этом месяце событий нет" description="Добавьте событие или выберите другой месяц." />}
        >
          {(items) => (
            <div className="flex flex-col gap-4">
              {groupByDay(items).map(([day, dayItems]) => (
                <section key={day} aria-label={dayTitle.format(new Date(`${day}T00:00:00`))}>
                  <h3 className="mb-2 text-sm font-semibold text-muted-foreground">{dayTitle.format(new Date(`${day}T00:00:00`))}</h3>
                  <ul className="flex flex-col gap-2">
                    {dayItems.map((item) => (
                      <ItemRow key={`${item.itemType}-${item.sourceId}`} item={item} onEdit={() => setEditing({ mode: 'edit', item })} />
                    ))}
                  </ul>
                </section>
              ))}
            </div>
          )}
        </QueryState>
      </Card>

      <Upcoming />
    </div>
  )
}

function ItemRow({ item, onEdit }: { item: CalendarItemResponse; onEdit: () => void }) {
  const queryClient = useQueryClient()
  const remove = useDeleteEvent({
    mutation: {
      onSuccess: async () => {
        await queryClient.invalidateQueries({ queryKey: getItemsQueryKey() })
        await queryClient.invalidateQueries({ queryKey: getUpcomingQueryKey() })
      },
    },
  })
  // Lessons and task deadlines come from other modules: only real events can be changed here.
  const isEvent = item.itemType === 'EVENT'

  return (
    <li className="flex flex-wrap items-center gap-3 rounded-card bg-surface p-3 shadow-sm">
      <span className="w-28 shrink-0 text-xs text-muted-foreground">{item.startsAt === item.endsAt ? formatTime(item.startsAt) : formatTimeRange(item.startsAt, item.endsAt)}</span>
      <span className="min-w-0 flex-1">
        <span className="block font-medium break-words">{item.title}</span>
        {item.description && <span className="block text-xs break-words text-muted-foreground">{item.description}</span>}
      </span>
      <Badge tone={itemTone(item)}>{EVENT_SUBTYPE_LABELS[item.subtype ?? ''] ?? item.subtype ?? 'Событие'}</Badge>
      {isEvent && (
        <>
          <Button variant="ghost" size="icon" aria-label={`Изменить: ${item.title}`} onClick={onEdit}>
            <Pencil className="size-4" />
          </Button>
          <Button
            variant="ghost"
            size="icon"
            aria-label={`Удалить: ${item.title}`}
            disabled={remove.isPending}
            onClick={() => remove.mutate({ eventId: item.sourceId! })}
          >
            <Trash2 className="size-4" />
          </Button>
        </>
      )}
      {remove.isError && (
        <span role="alert" className="basis-full text-xs text-danger">
          Не удалось удалить событие
        </span>
      )}
    </li>
  )
}

function EventForm({ editing, onDone }: { editing: NonNullable<Editing>; onDone: () => void }) {
  const queryClient = useQueryClient()
  const item = editing.mode === 'edit' ? editing.item : undefined
  const [title, setTitle] = useState(item?.title ?? '')
  const [description, setDescription] = useState(item?.description ?? '')
  const [startsAt, setStartsAt] = useState(toLocalInput(item?.startsAt))
  const [endsAt, setEndsAt] = useState(toLocalInput(item?.endsAt))
  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: getItemsQueryKey() })
    await queryClient.invalidateQueries({ queryKey: getUpcomingQueryKey() })
    onDone()
  }
  const create = useCreateEvent({ mutation: { onSuccess: refresh } })
  const update = useUpdateEvent({ mutation: { onSuccess: refresh } })
  const invalidRange = startsAt !== '' && endsAt !== '' && new Date(endsAt) <= new Date(startsAt)

  const submit = (e: FormEvent) => {
    e.preventDefault()
    const common = {
      title: title.trim(),
      description: description.trim() || undefined,
      startsAt: new Date(startsAt).toISOString(),
      endsAt: new Date(endsAt).toISOString(),
    }
    if (item) update.mutate({ eventId: item.sourceId!, data: common })
    else create.mutate({ data: { ...common, scope: 'PERSONAL' } })
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-3 rounded-card bg-surface-muted p-4" aria-label={item ? 'Изменение события' : 'Новое событие'}>
      <FormField label="Название">
        <Input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={200} required />
      </FormField>
      <FormField label="Описание">
        <textarea className={CONTROL_CLASS} rows={2} maxLength={1000} value={description} onChange={(e) => setDescription(e.target.value)} />
      </FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField label="Начало">
          <input type="datetime-local" required className={CONTROL_CLASS} value={startsAt} onChange={(e) => setStartsAt(e.target.value)} />
        </FormField>
        <FormField label="Конец">
          <input type="datetime-local" required className={CONTROL_CLASS} value={endsAt} onChange={(e) => setEndsAt(e.target.value)} />
        </FormField>
      </div>
      {invalidRange && (
        <p role="alert" className="text-sm text-danger">
          Конец должен быть позже начала
        </p>
      )}
      {(create.isError || update.isError) && (
        <p role="alert" className="text-sm text-danger">
          Не удалось сохранить событие
        </p>
      )}
      <div className="flex gap-2">
        <Button type="submit" disabled={create.isPending || update.isPending || !title.trim() || !startsAt || !endsAt || invalidRange}>
          Сохранить
        </Button>
        <Button variant="ghost" onClick={onDone}>
          Отмена
        </Button>
      </div>
    </form>
  )
}

function Upcoming() {
  const query = useUpcoming({ limit: 5 })
  return (
    <aside>
      <Card>
        <CardHeader title="Ближайшие события" />
        <QueryState query={query} isEmpty={(items) => items.length === 0} empty={<EmptyState title="Ближайших событий нет" />}>
          {(items) => (
            <ul className="flex flex-col gap-2">
              {items.map((item) => (
                <li key={`${item.itemType}-${item.sourceId}`} className="rounded-control bg-surface p-3 shadow-sm">
                  <p className="font-medium break-words">{item.title}</p>
                  <p className="text-xs text-muted-foreground">
                    {formatDayMonth(item.startsAt)}, {formatTimeRange(item.startsAt, item.endsAt)}
                  </p>
                </li>
              ))}
            </ul>
          )}
        </QueryState>
      </Card>
    </aside>
  )
}
