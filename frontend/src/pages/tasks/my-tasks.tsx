import { useQueryClient } from '@tanstack/react-query'
import { Plus } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import type { MyKindItem, StudentTaskResponse } from '@/api/generated/model'
import { getMyQueryKey, useAdvance, useCreatePersonal, useMy } from '@/api/generated/tasks/tasks'
import { problemMessage } from '@/api/http'
import { FormField, CONTROL_CLASS } from '@/components/form-field'
import { EmptyState, QueryState } from '@/components/states'
import { Avatar } from '@/components/ui/avatar'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { OverdueBadge } from '@/components/overdue-badge'
import { deadlineTone, formatDayMonth, isOverdue, TASK_STATUS } from '@/lib/format'
import { cn } from '@/lib/utils'
import { advanceLabel, isSubmitStep, isWebLink, KIND_LABELS } from './task-helpers'
import { useI18n } from '@/i18n/use-i18n'
import type { MessageKey } from '@/i18n/messages'

type Filter = { id: string; label: MessageKey; kind?: MyKindItem; done?: boolean }

const FILTERS: Filter[] = [
  { id: 'all', label: 'tasks.filter.all', done: false },
  { id: 'personal', label: 'tasks.filter.personal', kind: 'PERSONAL', done: false },
  { id: 'teacher', label: 'tasks.filter.teacher', kind: 'TEACHER', done: false },
  { id: 'group', label: 'tasks.filter.group', kind: 'GROUP', done: false },
  { id: 'done', label: 'tasks.filter.done', done: true },
]

export function MyTasks() {
  const [filterId, setFilterId] = useState('all')
  const { t } = useI18n()
  const [creating, setCreating] = useState(false)
  const filter = FILTERS.find((f) => f.id === filterId) ?? FILTERS[0]
  const query = useMy({ kind: filter.kind ? [filter.kind] : undefined, done: filter.done, page: 0, size: 50 })

  return (
    <Card className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-bold">{t('tasks.my')}</h1>
        <Button size="sm" onClick={() => setCreating((v) => !v)}>
          <Plus className="size-4" /> {t('tasks.new')}
        </Button>
      </div>

      {creating && <PersonalTaskForm onDone={() => setCreating(false)} />}

      <div role="group" aria-label={t('tasks.filter')} className="flex gap-2 overflow-x-auto pb-1">
        {FILTERS.map((f) => (
          <Button
            key={f.id}
            size="sm"
            variant={f.id === filterId ? 'primary' : 'outline'}
            aria-pressed={f.id === filterId}
            onClick={() => setFilterId(f.id)}
          >
            {t(f.label)}
          </Button>
        ))}
      </div>

      <QueryState
        query={query}
        isEmpty={(page) => (page.items ?? []).length === 0}
        empty={<EmptyState title={t('tasks.empty')} description={t('tasks.emptyHint')} />}
      >
        {(page) => (
          <ul className="flex flex-col gap-3">
            {(page.items ?? []).map((task) => (
              <TaskRow key={task.taskId} task={task} />
            ))}
          </ul>
        )}
      </QueryState>
    </Card>
  )
}

function TaskRow({ task }: { task: StudentTaskResponse }) {
  const queryClient = useQueryClient()
  const [submitting, setSubmitting] = useState(false)
  const { t } = useI18n()
  const advance = useAdvance({
    mutation: {
      onSuccess: async () => {
        setSubmitting(false)
        await queryClient.invalidateQueries({ queryKey: getMyQueryKey() })
      },
    },
  })
  const status = TASK_STATUS[task.status ?? 'TODO']
  const label = advanceLabel(task)
  const people = task.kind === 'GROUP' ? (task.assignees ?? []) : task.author ? [task.author] : []

  return (
    <li className="flex flex-col gap-3 rounded-card bg-surface p-3 shadow-sm sm:flex-row sm:items-center">
      <div className="min-w-0 flex-1">
        <p className="font-semibold break-words">{task.title}</p>
        <p className="text-xs text-muted-foreground">
          {[task.subjectName, KIND_LABELS[task.kind ?? ''] ?? task.kind].filter(Boolean).join(' · ')}
        </p>
      </div>
      <div className="flex flex-wrap items-center gap-2 sm:justify-end">
        {isOverdue(task.deadline, task.status) && <OverdueBadge />}
        {task.deadline && (
          <Badge tone={task.status === 'DONE' ? 'gray' : deadlineTone(task.deadline)}>{t('tasks.due', { date: formatDayMonth(task.deadline) })}</Badge>
        )}
        <span className="flex items-center -space-x-2">
          {people.slice(0, 3).map((p) => (
            <Avatar key={p.id} name={p.fullName ?? '?'} className="size-7 text-xs ring-2 ring-surface" />
          ))}
        </span>
        {task.score != null && (
          <span className="text-xs text-muted-foreground">
            {task.score}/{task.maxScore}
          </span>
        )}
        <Badge tone={status.tone}>{status.label}</Badge>
        {label && !submitting && (
          <Button
            size="sm"
            variant="soft"
            disabled={advance.isPending}
            onClick={() => (isSubmitStep(task) ? setSubmitting(true) : advance.mutate({ taskId: task.taskId! }))}
          >
            {label}
          </Button>
        )}
      </div>
      {submitting && (
        <SubmitForm
          title={task.title ?? ''}
          pending={advance.isPending}
          error={advance.isError ? problemMessage(advance.error, t('tasks.submitError')) : undefined}
          onSubmit={(data) => advance.mutate({ taskId: task.taskId!, data })}
          onCancel={() => {
            advance.reset()
            setSubmitting(false)
          }}
        />
      )}
      {advance.isError && !submitting && (
        <p role="alert" className={cn('text-xs text-danger sm:basis-full')}>
          {t('tasks.statusError')}
        </p>
      )}
    </li>
  )
}

/** «Сдать на проверку»: an optional link to the work and a comment for the teacher. */
function SubmitForm({
  title,
  pending,
  error,
  onSubmit,
  onCancel,
}: {
  title: string
  pending: boolean
  error?: string
  onSubmit: (data: { submissionLink?: string; submissionComment?: string }) => void
  onCancel: () => void
}) {
  const [link, setLink] = useState('')
  const { t } = useI18n()
  const [comment, setComment] = useState('')
  const badLink = link.trim() !== '' && !isWebLink(link.trim())

  const submit = (e: FormEvent) => {
    e.preventDefault()
    onSubmit({ submissionLink: link.trim() || undefined, submissionComment: comment.trim() || undefined })
  }

  return (
    <form onSubmit={submit} aria-label={t('tasks.submit.form', { title })} className="flex flex-col gap-3 rounded-card bg-surface-muted p-3 sm:basis-full">
      <FormField label={t('tasks.submit.link')}>
        <Input
          type="url"
          inputMode="url"
          value={link}
          onChange={(e) => setLink(e.target.value)}
          maxLength={500}
          placeholder="https://…"
          aria-invalid={badLink || undefined}
        />
      </FormField>
      {badLink && <p className="text-xs text-danger">{t('tasks.submit.badLink')}</p>}
      <FormField label={t('tasks.submit.comment')}>
        <textarea className={CONTROL_CLASS} rows={2} maxLength={1000} value={comment} onChange={(e) => setComment(e.target.value)} />
      </FormField>
      {error && (
        <p role="alert" className="text-xs text-danger">
          {error}
        </p>
      )}
      <div className="flex gap-2">
        <Button type="submit" size="sm" disabled={pending || badLink}>
          {t('tasks.submit.send')}
        </Button>
        <Button size="sm" variant="ghost" onClick={onCancel}>
          {t('action.cancel')}
        </Button>
      </div>
    </form>
  )
}

function PersonalTaskForm({ onDone }: { onDone: () => void }) {
  const queryClient = useQueryClient()
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [deadline, setDeadline] = useState('')
  const { t } = useI18n()
  const create = useCreatePersonal({
    mutation: {
      onSuccess: async () => {
        await queryClient.invalidateQueries({ queryKey: getMyQueryKey() })
        onDone()
      },
    },
  })

  const submit = (e: FormEvent) => {
    e.preventDefault()
    create.mutate({
      data: {
        title: title.trim(),
        description: description.trim() || undefined,
        deadline: deadline ? new Date(deadline).toISOString() : undefined,
      },
    })
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-3 rounded-card bg-surface-muted p-4" aria-label={t('tasks.form.personal')}>
      <FormField label={t('tasks.form.title')}>
        <Input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={200} required placeholder={t('tasks.form.titleHint')} />
      </FormField>
      <FormField label={t('tasks.form.description')}>
        <textarea className={CONTROL_CLASS} rows={2} value={description} onChange={(e) => setDescription(e.target.value)} />
      </FormField>
      <FormField label={t('tasks.form.deadline')}>
        <input type="datetime-local" className={CONTROL_CLASS} value={deadline} onChange={(e) => setDeadline(e.target.value)} />
      </FormField>
      {create.isError && (
        <p role="alert" className="text-sm text-danger">
          {t('tasks.form.createError')}
        </p>
      )}
      <div className="flex gap-2">
        <Button type="submit" disabled={create.isPending || !title.trim()}>
          {t('action.create')}
        </Button>
        <Button variant="ghost" onClick={onDone}>
          {t('action.cancel')}
        </Button>
      </div>
    </form>
  )
}
