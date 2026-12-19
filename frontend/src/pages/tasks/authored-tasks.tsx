import { useQueryClient } from '@tanstack/react-query'
import { ChevronDown, ExternalLink, Plus } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useGrades } from '@/api/generated/grades/grades'
import { useMyCourses } from '@/api/generated/schedule/schedule'
import type { AssignmentResponse, AuthoredTaskResponse } from '@/api/generated/model'
import {
  getAuthoredQueryKey,
  getDetailsQueryKey,
  useAccept,
  useAuthored,
  useCreateGroupTask,
  useCreateTeacherTask,
  useDetails,
  useScore,
  useSendBack,
} from '@/api/generated/tasks/tasks'
import { CONTROL_CLASS, FormField } from '@/components/form-field'
import { EmptyState, QueryState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { formatDayMonth, TASK_STATUS } from '@/lib/format'
import { isWebLink, KIND_LABELS } from './task-helpers'
import { useI18n } from '@/i18n/use-i18n'

/** Teacher's view: tasks they authored with submission progress; open one to accept, send back or score work. */
export function AuthoredTasks() {
  const [creating, setCreating] = useState(false)
  const { t } = useI18n()
  const query = useAuthored({ page: 0, size: 50 })

  return (
    <Card className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-bold">{t('tasks.authored')}</h1>
        <Button size="sm" onClick={() => setCreating((v) => !v)}>
          <Plus className="size-4" /> {t('tasks.new')}
        </Button>
      </div>

      {creating && <TeacherTaskForm onDone={() => setCreating(false)} />}

      <QueryState
        query={query}
        isEmpty={(page) => (page.items ?? []).length === 0}
        empty={<EmptyState title={t('tasks.authoredEmpty')} description={t('tasks.authoredEmptyHint')} />}
      >
        {(page) => (
          <ul className="flex flex-col gap-3">
            {(page.items ?? []).map((task) => (
              <AuthoredRow key={task.taskId} task={task} />
            ))}
          </ul>
        )}
      </QueryState>
    </Card>
  )
}

function AuthoredRow({ task }: { task: AuthoredTaskResponse }) {
  const [open, setOpen] = useState(false)
  const { t } = useI18n()
  // «Сдали» never exceeds «назначено»: keeps a broken count from showing «17 из 5».
  const assigned = task.assigned ?? 0
  const done = Math.min(task.done ?? 0, assigned)

  return (
    <li className="rounded-card bg-surface p-3 shadow-sm">
      <button
        type="button"
        aria-expanded={open}
        onClick={() => setOpen((v) => !v)}
        className="flex w-full cursor-pointer flex-wrap items-center gap-3 text-left"
      >
        <span className="min-w-0 flex-1">
          <span className="block font-semibold break-words">{task.title}</span>
          <span className="block text-xs text-muted-foreground">
            {[task.subjectName, KIND_LABELS[task.kind ?? ''] ?? task.kind].filter(Boolean).join(' · ')}
          </span>
        </span>
        {task.deadline && <Badge tone="gray">{t('tasks.due', { date: formatDayMonth(task.deadline) })}</Badge>}
        <Badge tone="orange">{t('tasks.underReview', { n: task.submitted ?? 0 })}</Badge>
        <Badge tone="green">
          {t('tasks.doneOf', { done, total: assigned })}
        </Badge>
        <ChevronDown className={open ? 'size-4 rotate-180' : 'size-4'} aria-hidden />
      </button>
      {open && <Assignments taskId={task.taskId!} />}
    </li>
  )
}

function Assignments({ taskId }: { taskId: number }) {
  const query = useDetails(taskId)
  const { t } = useI18n()
  return (
    <div className="mt-3 border-t border-border pt-3">
      <QueryState
        query={query}
        isEmpty={(d) => (d.assignments ?? []).length === 0}
        empty={<EmptyState title={t('tasks.noAssignees')} />}
      >
        {(d) => (
          <ul className="flex flex-col gap-2">
            {(d.assignments ?? []).map((a) => (
              <AssignmentRow key={a.student?.id} taskId={taskId} maxScore={d.maxScore} assignment={a} />
            ))}
          </ul>
        )}
      </QueryState>
    </div>
  )
}

function AssignmentRow({ taskId, maxScore, assignment }: { taskId: number; maxScore?: number; assignment: AssignmentResponse }) {
  const queryClient = useQueryClient()
  const studentId = assignment.student!.id!
  const [score, setScore] = useState(assignment.score?.toString() ?? '')
  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: getDetailsQueryKey(taskId) })
    await queryClient.invalidateQueries({ queryKey: getAuthoredQueryKey() })
  }
  const accept = useAccept({ mutation: { onSuccess: refresh } })
  const sendBack = useSendBack({ mutation: { onSuccess: refresh } })
  const grade = useScore({ mutation: { onSuccess: refresh } })
  const busy = accept.isPending || sendBack.isPending || grade.isPending
  const failed = accept.isError || sendBack.isError || grade.isError
  const status = TASK_STATUS[assignment.status ?? 'TODO']
  const { t } = useI18n()

  return (
    <li className="flex flex-wrap items-center gap-2 text-sm">
      <span className="min-w-0 flex-1 break-words">{assignment.student?.fullName}</span>
      <Badge tone={status.tone}>{status.label}</Badge>
      {assignment.status === 'SUBMITTED' && (
        <>
          <Button size="sm" variant="soft" disabled={busy} onClick={() => accept.mutate({ taskId, studentId })}>
            {t('tasks.accept')}
          </Button>
          <Button size="sm" variant="outline" disabled={busy} onClick={() => sendBack.mutate({ taskId, studentId })}>
            {t('tasks.sendBack')}
          </Button>
        </>
      )}
      {assignment.status === 'DONE' && (
        <form
          className="flex items-center gap-1"
          onSubmit={(e) => {
            e.preventDefault()
            grade.mutate({ taskId, studentId, data: { score: Number(score) } })
          }}
        >
          <input
            aria-label={t('tasks.scoreAria', { name: assignment.student?.fullName ?? '' })}
            type="number"
            min={0}
            max={maxScore}
            className={`${CONTROL_CLASS} h-8 w-20 py-0`}
            value={score}
            onChange={(e) => setScore(e.target.value)}
          />
          {maxScore != null && <span className="text-xs text-muted-foreground">/ {maxScore}</span>}
          <Button type="submit" size="sm" variant="soft" disabled={busy || score === ''}>
            {t('tasks.grade')}
          </Button>
        </form>
      )}
      {(assignment.submissionLink || assignment.submissionComment) && (
        <div className="flex basis-full flex-col gap-1 rounded-control bg-surface-muted px-3 py-2 text-xs">
          {assignment.submissionLink && isWebLink(assignment.submissionLink) && (
            <a
              href={assignment.submissionLink}
              target="_blank"
              rel="noopener noreferrer"
              className="flex items-center gap-1 font-medium break-all text-primary hover:underline"
            >
              <ExternalLink className="size-3.5 shrink-0" aria-hidden />
              {assignment.submissionLink}
            </a>
          )}
          {assignment.submissionComment && (
            <p className="break-words whitespace-pre-line text-muted-foreground">«{assignment.submissionComment}»</p>
          )}
        </div>
      )}
      {failed && (
        <span role="alert" className="basis-full text-xs text-danger">
          {t('tasks.actionError')}
        </span>
      )}
    </li>
  )
}

function TeacherTaskForm({ onDone }: { onDone: () => void }) {
  const queryClient = useQueryClient()
  const courses = useMyCourses()
  const [courseId, setCourseId] = useState('')
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [deadline, setDeadline] = useState('')
  const [maxScore, setMaxScore] = useState('')
  const [team, setTeam] = useState(false)
  const { t } = useI18n()
  const [studentIds, setStudentIds] = useState<number[]>([])
  const options = {
    mutation: {
      onSuccess: async () => {
        await queryClient.invalidateQueries({ queryKey: getAuthoredQueryKey() })
        onDone()
      },
    },
  }
  const createTeacher = useCreateTeacherTask(options)
  const createGroup = useCreateGroupTask(options)
  const create = team ? createGroup : createTeacher
  // The students of the chosen course (the API has no separate group-members endpoint).
  const students = useGrades(Number(courseId), { query: { enabled: team && courseId !== '' } })
  const toggleStudent = (id: number) =>
    setStudentIds((ids) => (ids.includes(id) ? ids.filter((i) => i !== id) : [...ids, id]))

  const submit = (e: FormEvent) => {
    e.preventDefault()
    const data = {
      title: title.trim(),
      description: description.trim() || undefined,
      courseId: Number(courseId),
      deadline: new Date(deadline).toISOString(),
      maxScore: maxScore ? Number(maxScore) : undefined,
    }
    if (team) createGroup.mutate({ data: { ...data, studentIds } })
    else createTeacher.mutate({ data })
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-3 rounded-card bg-surface-muted p-4" aria-label={t('tasks.form.teacher')}>
      <FormField label={t('tasks.form.kind')}>
        <select className={CONTROL_CLASS} value={team ? 'group' : 'teacher'} onChange={(e) => setTeam(e.target.value === 'group')}>
          <option value="teacher">{t('tasks.form.kindTeacher')}</option>
          <option value="group">{t('tasks.form.kindGroup')}</option>
        </select>
      </FormField>
      <FormField label={t('tasks.form.course')}>
        <select
          className={CONTROL_CLASS}
          value={courseId}
          onChange={(e) => {
            setCourseId(e.target.value)
            setStudentIds([])
          }}
          required
        >
          <option value="">{t('tasks.form.chooseCourse')}</option>
          {(courses.data ?? []).map((c) => (
            <option key={c.id} value={c.id}>
              {c.subjectName} · {c.groupCode}
            </option>
          ))}
        </select>
      </FormField>
      {team && (
        <fieldset className="flex flex-col gap-1 text-sm">
          <legend className="mb-1 font-medium">{t('tasks.form.team')}</legend>
          {courseId === '' ? (
            <p className="text-muted-foreground">{t('tasks.form.courseFirst')}</p>
          ) : (
            <QueryState query={students} isEmpty={(list) => list.length === 0} empty={<EmptyState title={t('tasks.form.noStudents')} />}>
              {(list) => (
                <ul className="grid gap-1 sm:grid-cols-2">
                  {list.map((g) => (
                    <li key={g.student?.id}>
                      <label className="flex cursor-pointer items-center gap-2">
                        <input
                          type="checkbox"
                          checked={studentIds.includes(g.student!.id!)}
                          onChange={() => toggleStudent(g.student!.id!)}
                        />
                        {g.student?.fullName}
                      </label>
                    </li>
                  ))}
                </ul>
              )}
            </QueryState>
          )}
        </fieldset>
      )}
      <FormField label={t('tasks.form.title')}>
        <Input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={200} required />
      </FormField>
      <FormField label={t('tasks.form.description')}>
        <textarea className={CONTROL_CLASS} rows={2} value={description} onChange={(e) => setDescription(e.target.value)} />
      </FormField>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField label={t('tasks.form.deadline')}>
          <input type="datetime-local" required className={CONTROL_CLASS} value={deadline} onChange={(e) => setDeadline(e.target.value)} />
        </FormField>
        <FormField label={t('tasks.form.maxScore')}>
          <input type="number" min={1} className={CONTROL_CLASS} value={maxScore} onChange={(e) => setMaxScore(e.target.value)} />
        </FormField>
      </div>
      {create.isError && (
        <p role="alert" className="text-sm text-danger">
          {t('tasks.form.createError')}
        </p>
      )}
      <div className="flex gap-2">
        <Button type="submit" disabled={create.isPending || !title.trim() || !courseId || !deadline || (team && studentIds.length < 2)}>
          {t('action.create')}
        </Button>
        <Button variant="ghost" onClick={onDone}>
          {t('action.cancel')}
        </Button>
      </div>
    </form>
  )
}
