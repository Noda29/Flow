import { Trash2, UserCog } from 'lucide-react'
import { useState } from 'react'
import { useListSubjects } from '@/api/generated/admin-catalog/admin-catalog'
import {
  getAdminCoursesQueryKey,
  useAdminCourses,
  useCreateCourse,
  useDeleteCourse,
  useReassign,
} from '@/api/generated/admin-courses/admin-courses'
import { useAdminGroups } from '@/api/generated/admin-groups/admin-groups'
import type { CourseResponse } from '@/api/generated/model'
import { EmptyState, QueryState } from '@/components/states'
import { Button } from '@/components/ui/button'
import { Card, CardHeader } from '@/components/ui/card'
import { FormError, SelectField, TextField } from './admin-ui'
import { ALL, confirmDelete, useInvalidate } from './admin-utils'
import { useI18n } from '@/i18n/use-i18n'

export function CoursesSection() {
  const { t } = useI18n()
  const query = useAdminCourses(ALL)
  const invalidate = useInvalidate()
  const refresh = () => invalidate(getAdminCoursesQueryKey())

  return (
    <div className="flex flex-col gap-5">
      <CreateCourseForm onDone={refresh} />
      <Card>
        <CardHeader title={t('admin.courses.title')} />
        <QueryState query={query} isEmpty={(d) => !d.items?.length} empty={<EmptyState title={t('admin.courses.empty')} />}>
          {(d) => (
            <ul className="flex flex-col divide-y divide-border">
              {d.items?.map((c) => <CourseRow key={c.id} course={c} onChanged={refresh} />)}
            </ul>
          )}
        </QueryState>
      </Card>
    </div>
  )
}

function CreateCourseForm({ onDone }: { onDone: () => void }) {
  const { t } = useI18n()
  const groups = useAdminGroups(ALL)
  const subjects = useListSubjects(ALL)
  const [groupId, setGroupId] = useState('')
  const [subjectId, setSubjectId] = useState('')
  const [teacherId, setTeacherId] = useState('')
  const create = useCreateCourse()

  return (
    <Card>
      <CardHeader title={t('admin.courses.new')} />
      <form
        className="grid gap-3 md:grid-cols-3"
        onSubmit={(e) => {
          e.preventDefault()
          create.mutate(
            { data: { groupId: Number(groupId), subjectId: Number(subjectId), teacherId: Number(teacherId) } },
            { onSuccess: () => { setTeacherId(''); onDone() } },
          )
        }}
      >
        <SelectField label={t('admin.courses.group')} value={groupId} onValueChange={setGroupId} required options={(groups.data?.items ?? []).map((g) => ({ value: g.id!, label: g.code ?? '' }))} />
        <SelectField label={t('admin.courses.subject')} value={subjectId} onValueChange={setSubjectId} required options={(subjects.data?.items ?? []).map((s) => ({ value: s.id!, label: s.name ?? '' }))} />
        <TextField label={t('admin.courses.teacherId')} type="number" min={1} value={teacherId} onValueChange={setTeacherId} required />
        <div className="flex flex-col gap-3 md:col-span-3">
          <FormError error={create.error} />
          <Button type="submit" disabled={create.isPending || !groupId || !subjectId || !teacherId} className="self-start">
            {t('admin.courses.create')}
          </Button>
        </div>
      </form>
    </Card>
  )
}

function CourseRow({ course, onChanged }: { course: CourseResponse; onChanged: () => void }) {
  const { t } = useI18n()
  const courseId = course.id!
  const [teacherId, setTeacherId] = useState('')
  const reassign = useReassign()
  const remove = useDeleteCourse()
  const title = `${course.subjectName} — ${course.groupCode}`

  return (
    <li className="flex flex-col gap-2 py-3">
      <div className="flex flex-wrap items-center gap-2">
        <span className="flex-1 font-semibold">{title}</span>
        <span className="text-sm text-muted-foreground">
          {t('admin.courses.course', { id: courseId })} · {course.teacherName ?? t('admin.courses.teacher', { id: course.teacherId ?? '' })}
        </span>
        <Button
          variant="ghost"
          size="icon"
          aria-label={t('admin.courses.delete', { name: title })}
          onClick={() => confirmDelete(t('admin.courses.what', { name: title })) && remove.mutate({ courseId }, { onSuccess: onChanged })}
        >
          <Trash2 className="size-4" />
        </Button>
      </div>
      <form
        className="flex flex-wrap items-end gap-2"
        onSubmit={(e) => {
          e.preventDefault()
          reassign.mutate({ courseId, data: { teacherId: Number(teacherId) } }, { onSuccess: () => { setTeacherId(''); onChanged() } })
        }}
      >
        <TextField label={t('admin.courses.newTeacher', { name: title })} type="number" min={1} value={teacherId} onValueChange={setTeacherId} className="w-72" />
        <Button type="submit" variant="soft" size="sm" className="mb-2" disabled={!teacherId || reassign.isPending}>
          <UserCog className="size-4" /> {t('admin.courses.change')}
        </Button>
      </form>
      <FormError error={reassign.error ?? remove.error} />
    </li>
  )
}
