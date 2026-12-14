import { Trash2 } from 'lucide-react'
import { useState } from 'react'
import { useListRooms } from '@/api/generated/admin-catalog/admin-catalog'
import { useAdminCourses } from '@/api/generated/admin-courses/admin-courses'
import { useCreateLesson, useDeleteLesson, useReschedule } from '@/api/generated/admin-lessons/admin-lessons'
import { CreateLessonRequestType, type LessonResponse } from '@/api/generated/model'
import { Button } from '@/components/ui/button'
import { Card, CardHeader } from '@/components/ui/card'
import { formatLongDate } from '@/lib/format'
import { FormError, SelectField, TextField } from './admin-ui'
import { ALL, confirmDelete, toInstant } from './admin-utils'

type LessonType = (typeof CreateLessonRequestType)[keyof typeof CreateLessonRequestType]

const TYPE_OPTIONS: { value: LessonType; label: string }[] = [
  { value: 'LECTURE', label: 'Лекция' },
  { value: 'PRACTICE', label: 'Практика' },
  { value: 'LAB_WORK', label: 'Лабораторная' },
  { value: 'EXAM', label: 'Экзамен' },
]

/**
 * The backend has no admin «list lessons» endpoint, so lessons created in this session
 * are listed below the form and can be rescheduled or deleted from there.
 */
export function LessonsSection() {
  const courses = useAdminCourses(ALL)
  const rooms = useListRooms(ALL)
  const [courseId, setCourseId] = useState('')
  const [roomId, setRoomId] = useState('')
  const [type, setType] = useState<LessonType | ''>('')
  const [startsAt, setStartsAt] = useState('')
  const [endsAt, setEndsAt] = useState('')
  const [topic, setTopic] = useState('')
  const [created, setCreated] = useState<LessonResponse[]>([])
  const create = useCreateLesson()

  return (
    <div className="flex flex-col gap-5">
      <Card>
        <CardHeader title="Новое занятие" />
        <form
          className="grid gap-3 md:grid-cols-2"
          onSubmit={(e) => {
            e.preventDefault()
            if (!type) return
            create.mutate(
              {
                data: {
                  courseId: Number(courseId),
                  roomId: Number(roomId),
                  type,
                  startsAt: toInstant(startsAt),
                  endsAt: toInstant(endsAt),
                  topic: topic.trim() || undefined,
                },
              },
              { onSuccess: (lesson) => { setCreated((prev) => [lesson, ...prev]); setTopic('') } },
            )
          }}
        >
          <SelectField label="Курс" value={courseId} onValueChange={setCourseId} required options={(courses.data?.items ?? []).map((c) => ({ value: c.id!, label: `${c.subjectName} — ${c.groupCode}` }))} />
          <SelectField label="Аудитория" value={roomId} onValueChange={setRoomId} required options={(rooms.data?.items ?? []).map((r) => ({ value: r.id!, label: r.code ?? '' }))} />
          <SelectField label="Тип занятия" value={type} onValueChange={(v) => setType(v as LessonType | '')} required options={TYPE_OPTIONS} />
          <TextField label="Тема" value={topic} onValueChange={setTopic} maxLength={200} />
          <TextField label="Начало" type="datetime-local" value={startsAt} onValueChange={setStartsAt} required />
          <TextField label="Конец" type="datetime-local" value={endsAt} onValueChange={setEndsAt} required />
          <div className="flex flex-col gap-3 md:col-span-2">
            <FormError error={create.error} />
            <Button type="submit" disabled={create.isPending || !courseId || !roomId || !type || !startsAt || !endsAt} className="self-start">
              Создать занятие
            </Button>
          </div>
        </form>
      </Card>

      {created.length > 0 && (
        <Card>
          <CardHeader title="Созданные в этой сессии" />
          <ul className="flex flex-col divide-y divide-border">
            {created.map((l) => (
              <CreatedLesson key={l.id} lesson={l} rooms={rooms.data?.items ?? []} onChange={(next) => setCreated((prev) => prev.map((x) => (x.id === next.id ? next : x)))} onDeleted={() => setCreated((prev) => prev.filter((x) => x.id !== l.id))} />
            ))}
          </ul>
        </Card>
      )}
    </div>
  )
}

function CreatedLesson({
  lesson,
  rooms,
  onChange,
  onDeleted,
}: {
  lesson: LessonResponse
  rooms: { id?: number; code?: string }[]
  onChange: (l: LessonResponse) => void
  onDeleted: () => void
}) {
  const lessonId = lesson.id!
  const [startsAt, setStartsAt] = useState('')
  const [endsAt, setEndsAt] = useState('')
  const [roomId, setRoomId] = useState('')
  const reschedule = useReschedule()
  const remove = useDeleteLesson()
  const title = `${lesson.subjectName} · ${lesson.groupCode}`

  return (
    <li className="flex flex-col gap-2 py-3">
      <div className="flex flex-wrap items-center gap-2">
        <span className="flex-1 font-semibold">{title}</span>
        <span className="text-sm text-muted-foreground">
          {lesson.startsAt ? formatLongDate(new Date(lesson.startsAt)) : ''} · ауд. {lesson.roomCode}
        </span>
        <Button
          variant="ghost"
          size="icon"
          aria-label={`Удалить занятие ${title}`}
          onClick={() => confirmDelete(`занятие «${title}»`) && remove.mutate({ lessonId }, { onSuccess: onDeleted })}
        >
          <Trash2 className="size-4" />
        </Button>
      </div>
      <form
        className="flex flex-wrap items-end gap-2"
        onSubmit={(e) => {
          e.preventDefault()
          reschedule.mutate(
            { lessonId, data: { startsAt: toInstant(startsAt), endsAt: toInstant(endsAt), roomId: roomId ? Number(roomId) : undefined } },
            { onSuccess: onChange },
          )
        }}
      >
        <TextField label={`Новое начало (${title})`} type="datetime-local" value={startsAt} onValueChange={setStartsAt} required />
        <TextField label={`Новый конец (${title})`} type="datetime-local" value={endsAt} onValueChange={setEndsAt} required />
        <SelectField label="Другая аудитория" placeholder="Та же" value={roomId} onValueChange={setRoomId} options={rooms.map((r) => ({ value: r.id!, label: r.code ?? '' }))} />
        <Button type="submit" variant="soft" size="sm" className="mb-2" disabled={reschedule.isPending}>
          Перенести
        </Button>
      </form>
      <FormError error={reschedule.error ?? remove.error} />
    </li>
  )
}
