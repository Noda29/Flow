import { useQueryClient } from '@tanstack/react-query'
import { Pin, Plus, Search, Trash2 } from 'lucide-react'
import { useEffect, useState, type FormEvent } from 'react'
import type { NoteSummaryResponse } from '@/api/generated/model'
import {
  getGetNoteQueryKey,
  getNotesQueryKey,
  useCreateNote,
  useDeleteNote,
  useGetNote,
  useNotes,
  useUpdateNote,
} from '@/api/generated/notes/notes'
import { CONTROL_CLASS, FormField } from '@/components/form-field'
import { EmptyState, ErrorState, ListSkeleton, QueryState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { formatDayMonth } from '@/lib/format'

/** The editor shows either a new note or the note with this id. */
type Editing = { id: number } | 'new' | null

/** docs/design/notes.jpg — «Идеи и заметки»: search, cards and an editor on the right (the mockup's «Быстрая заметка»). */
export function NotesPage() {
  const [search, setSearch] = useState('')
  const [debounced, setDebounced] = useState('')
  const [editing, setEditing] = useState<Editing>(null)
  const [tag, setTag] = useState<string | null>(null)

  // Wait for a pause in typing, so each keystroke does not become a request.
  useEffect(() => {
    const t = setTimeout(() => setDebounced(search.trim()), 300)
    return () => clearTimeout(t)
  }, [search])

  const query = useNotes({ q: debounced || undefined, tag: tag ?? undefined, page: 0, size: 50 })
  // Tag chips come from the unfiltered list (same request as `query` while nothing is filtered, so it is cached).
  const allNotes = useNotes({ page: 0, size: 50 })
  const allTags = [...new Set((allNotes.data?.items ?? []).flatMap((n) => n.tags ?? []))].sort()

  return (
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_22rem] [&>*]:min-w-0">
      <Card className="flex flex-col gap-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h1 className="text-2xl font-bold">Идеи и заметки</h1>
            <p className="text-sm text-muted-foreground">Собирай мысли, черновики, идеи и полезные ссылки</p>
          </div>
          <Button onClick={() => setEditing('new')}>
            <Plus className="size-4" /> Новая заметка
          </Button>
        </div>

        <Input
          icon={<Search className="size-4" />}
          type="search"
          aria-label="Поиск по заметкам"
          placeholder="Поиск по заметкам"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />

        {allTags.length > 0 && (
          <div role="group" aria-label="Фильтр по тегу" className="flex gap-2 overflow-x-auto pb-1">
            <Button size="sm" variant={tag === null ? 'primary' : 'outline'} aria-pressed={tag === null} onClick={() => setTag(null)}>
              Все
            </Button>
            {allTags.map((t) => (
              <Button key={t} size="sm" variant={tag === t ? 'primary' : 'outline'} aria-pressed={tag === t} onClick={() => setTag(t)}>
                #{t}
              </Button>
            ))}
          </div>
        )}

        <QueryState
          query={query}
          isEmpty={(page) => (page.items ?? []).length === 0}
          empty={
            <EmptyState
              title={debounced || tag ? 'Ничего не найдено' : 'Заметок пока нет'}
              description={debounced || tag ? 'Попробуйте другой запрос или тег.' : 'Запишите первую мысль, пока не забыли.'}
            />
          }
        >
          {(page) => (
            <ul className="grid gap-3 sm:grid-cols-2">
              {(page.items ?? []).map((note) => (
                <NoteCard key={note.id} note={note} active={typeof editing === 'object' && editing?.id === note.id} onOpen={() => setEditing({ id: note.id! })} />
              ))}
            </ul>
          )}
        </QueryState>
      </Card>

      <aside>
        <Card>
          {editing === null && (
            <EmptyState title="Выберите заметку" description="Или создайте новую, чтобы записать мысль." />
          )}
          {editing === 'new' && <NoteEditor key="new" onClose={() => setEditing(null)} />}
          {typeof editing === 'object' && editing !== null && (
            <ExistingNote key={editing.id} id={editing.id} onClose={() => setEditing(null)} />
          )}
        </Card>
      </aside>
    </div>
  )
}

function NoteCard({ note, active, onOpen }: { note: NoteSummaryResponse; active: boolean; onOpen: () => void }) {
  return (
    <li>
      <button
        type="button"
        onClick={onOpen}
        aria-pressed={active}
        className={`flex h-full w-full cursor-pointer flex-col gap-2 rounded-card bg-surface p-4 text-left shadow-sm ring-2 ${active ? 'ring-primary' : 'ring-transparent'}`}
      >
        <span className="flex items-start justify-between gap-2">
          <span className="font-semibold break-words">
            {note.pinned && <Pin aria-label="Закреплена" className="mr-1 inline size-4 text-primary" />}
            {note.title}
          </span>
          <span className="shrink-0 text-xs text-muted-foreground">{formatDayMonth(note.updatedAt)}</span>
        </span>
        {note.preview && <span className="line-clamp-3 text-sm break-words text-muted-foreground">{note.preview}</span>}
        {(note.tags ?? []).length > 0 && (
          <span className="flex flex-wrap gap-1">
            {(note.tags ?? []).map((t) => (
              <Badge key={t}>#{t}</Badge>
            ))}
          </span>
        )}
      </button>
    </li>
  )
}

function ExistingNote({ id, onClose }: { id: number; onClose: () => void }) {
  const query = useGetNote(id)
  if (query.isPending) return <ListSkeleton rows={2} />
  if (query.isError || !query.data) return <ErrorState onRetry={() => query.refetch()} />
  return (
    <NoteEditor
      noteId={id}
      initialTitle={query.data.title ?? ''}
      initialContent={query.data.content ?? ''}
      initialPinned={query.data.pinned ?? false}
      initialTags={query.data.tags ?? []}
      onClose={onClose}
    />
  )
}

type EditorProps = {
  noteId?: number
  initialTitle?: string
  initialContent?: string
  initialPinned?: boolean
  initialTags?: string[]
  onClose: () => void
}

/** «диплом, идеи» → ['диплом', 'идеи']; the backend normalizes case and duplicates, we only split and trim. */
function parseTags(text: string): string[] {
  return text.split(',').map((t) => t.trim().replace(/^#/, '')).filter(Boolean)
}

function NoteEditor({ noteId, initialTitle = '', initialContent = '', initialPinned = false, initialTags = [], onClose }: EditorProps) {
  const queryClient = useQueryClient()
  const [title, setTitle] = useState(initialTitle)
  const [content, setContent] = useState(initialContent)
  const [pinned, setPinned] = useState(initialPinned)
  const [tagsText, setTagsText] = useState(initialTags.join(', '))
  const [confirmDelete, setConfirmDelete] = useState(false)
  const parsedTags = parseTags(tagsText)
  const tagsInvalid = parsedTags.length > 5 || parsedTags.some((t) => t.length > 30)

  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: getNotesQueryKey() })
    if (noteId !== undefined) await queryClient.invalidateQueries({ queryKey: getGetNoteQueryKey(noteId) })
  }
  const create = useCreateNote({ mutation: { onSuccess: async () => { await refresh(); onClose() } } })
  const update = useUpdateNote({ mutation: { onSuccess: async () => { await refresh(); onClose() } } })
  const remove = useDeleteNote({ mutation: { onSuccess: async () => { await refresh(); onClose() } } })
  const saving = create.isPending || update.isPending
  const failed = create.isError || update.isError || remove.isError

  const submit = (e: FormEvent) => {
    e.preventDefault()
    // PUT replaces everything: pinned and tags are always sent, otherwise the note would be unpinned and lose its tags.
    const data = { title: title.trim(), content: content.trim() || undefined, pinned, tags: parsedTags }
    if (noteId === undefined) create.mutate({ data })
    else update.mutate({ noteId, data })
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-3" aria-label={noteId === undefined ? 'Новая заметка' : 'Редактирование заметки'}>
      <h2 className="text-base font-semibold">{noteId === undefined ? 'Быстрая заметка' : 'Редактирование'}</h2>
      <FormField label="Заголовок">
        <Input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={200} required />
      </FormField>
      <FormField label="Текст">
        <textarea className={CONTROL_CLASS} rows={8} value={content} onChange={(e) => setContent(e.target.value)} placeholder="Запиши мысль, пока не забыл…" />
      </FormField>
      <FormField label="Теги (через запятую, до 5)">
        <Input value={tagsText} onChange={(e) => setTagsText(e.target.value)} placeholder="диплом, идеи" />
      </FormField>
      {tagsInvalid && (
        <p role="alert" className="text-sm text-danger">
          Не больше 5 тегов, каждый до 30 символов
        </p>
      )}
      <label className="flex cursor-pointer items-center gap-2 text-sm">
        <input type="checkbox" checked={pinned} onChange={(e) => setPinned(e.target.checked)} />
        Закрепить заметку
      </label>
      {failed && (
        <p role="alert" className="text-sm text-danger">
          Не удалось сохранить заметку
        </p>
      )}
      <div className="flex flex-wrap gap-2">
        <Button type="submit" disabled={saving || !title.trim() || tagsInvalid}>
          Сохранить
        </Button>
        <Button variant="ghost" onClick={onClose}>
          Закрыть
        </Button>
        {noteId !== undefined &&
          (confirmDelete ? (
            <Button variant="outline" className="text-danger" disabled={remove.isPending} onClick={() => remove.mutate({ noteId })}>
              Точно удалить?
            </Button>
          ) : (
            <Button variant="outline" aria-label="Удалить заметку" onClick={() => setConfirmDelete(true)}>
              <Trash2 className="size-4" /> Удалить
            </Button>
          ))}
      </div>
    </form>
  )
}
