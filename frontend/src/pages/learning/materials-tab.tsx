import { useState, type FormEvent } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { ExternalLink, FileText, FolderOpen, Link2, Plus, Trash2 } from 'lucide-react'
import {
  getCourseMaterialsQueryKey,
  useCourseMaterials,
  useCreateCourseMaterial,
  useDeleteCourseMaterial,
} from '@/api/generated/course-materials/course-materials'
import { CreateMaterialRequestKind, type CourseResponse, type MaterialResponse } from '@/api/generated/model'
import { useMyCourses } from '@/api/generated/schedule/schedule'
import { problemMessage } from '@/api/http'
import { useAuth } from '@/auth/use-auth'
import { EmptyState, QueryState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { formatDayMonth } from '@/lib/format'
import { cn } from '@/lib/utils'

/** «Материалы»: pick a course, see its files and links; the course teacher can add and remove them. */
export function MaterialsTab() {
  const courses = useMyCourses()
  const [selectedId, setSelectedId] = useState<number>()

  return (
    <section className="flex flex-col gap-4">
      <h1 className="text-2xl font-bold">Материалы</h1>
      <QueryState
        query={courses}
        isEmpty={(data) => data.length === 0}
        empty={<EmptyState icon={<FolderOpen className="size-6" />} title="Курсов пока нет" />}
      >
        {(list) => {
          const course = list.find((c) => c.id === selectedId) ?? list[0]
          // A student's courses all belong to one group; the group code only helps a teacher with several groups.
          const showGroup = new Set(list.map((c) => c.groupCode)).size > 1
          return (
            <>
              <div role="tablist" aria-label="Курс" className="flex gap-2 overflow-x-auto pb-1">
                {list.map((c) => (
                  <button
                    key={c.id}
                    type="button"
                    role="tab"
                    aria-selected={c.id === course.id}
                    onClick={() => setSelectedId(c.id)}
                    className={cn(
                      'shrink-0 rounded-control px-4 py-2 text-sm font-medium whitespace-nowrap transition-colors',
                      c.id === course.id ? 'bg-primary text-primary-foreground' : 'bg-surface-muted hover:bg-primary-soft',
                    )}
                  >
                    {c.subjectName}
                    {showGroup && c.groupCode && <span className="ml-1 opacity-70">· {c.groupCode}</span>}
                  </button>
                ))}
              </div>
              <CourseMaterials key={course.id} course={course} />
            </>
          )
        }}
      </QueryState>
    </section>
  )
}

function CourseMaterials({ course }: { course: CourseResponse }) {
  const courseId = course.id!
  const { user } = useAuth()
  const isTeacher = user?.id !== undefined && user.id === course.teacherId
  const materials = useCourseMaterials(courseId)

  return (
    <div className="flex flex-col gap-4">
      {isTeacher && <AddMaterialForm courseId={courseId} />}
      <QueryState
        query={materials}
        isEmpty={(data) => data.length === 0}
        empty={
          <EmptyState
            icon={<FolderOpen className="size-6" />}
            title="Материалов пока нет"
            description={isTeacher ? 'Добавьте первую ссылку или файл для группы.' : 'Преподаватель ещё ничего не добавил.'}
          />
        }
      >
        {(list) => (
          <ul className="flex flex-col gap-2">
            {list.map((m) => (
              <MaterialRow key={m.id} courseId={courseId} material={m} canDelete={isTeacher} />
            ))}
          </ul>
        )}
      </QueryState>
    </div>
  )
}

function MaterialRow({ courseId, material, canDelete }: { courseId: number; material: MaterialResponse; canDelete: boolean }) {
  const queryClient = useQueryClient()
  const remove = useDeleteCourseMaterial({
    mutation: { onSuccess: () => queryClient.invalidateQueries({ queryKey: getCourseMaterialsQueryKey(courseId) }) },
  })
  const isFile = material.kind === 'FILE'
  const Icon = isFile ? FileText : Link2

  return (
    <li className="flex items-center gap-3 rounded-card bg-surface p-3 shadow-sm">
      <span className="grid size-10 shrink-0 place-items-center rounded-control bg-primary-soft text-primary">
        <Icon className="size-5" aria-hidden />
      </span>
      <div className="min-w-0 flex-1">
        <a
          href={material.url}
          target="_blank"
          rel="noopener noreferrer"
          className="flex items-center gap-1 font-medium break-words hover:text-primary"
        >
          {material.title}
          <ExternalLink className="size-3.5 shrink-0" aria-hidden />
        </a>
        <p className="text-xs text-muted-foreground">
          {[material.author, formatDayMonth(material.createdAt)].filter(Boolean).join(' · ')}
        </p>
      </div>
      <Badge tone={isFile ? 'orange' : 'violet'}>{isFile ? 'Файл' : 'Ссылка'}</Badge>
      {canDelete && (
        <Button
          variant="ghost"
          size="icon"
          aria-label={`Удалить «${material.title}»`}
          disabled={remove.isPending}
          onClick={() => {
            if (window.confirm(`Удалить «${material.title}»? Студенты больше не увидят этот материал.`)) {
              remove.mutate({ courseId, materialId: material.id! })
            }
          }}
        >
          <Trash2 className="size-4" />
        </Button>
      )}
    </li>
  )
}

function AddMaterialForm({ courseId }: { courseId: number }) {
  const queryClient = useQueryClient()
  const [title, setTitle] = useState('')
  const [url, setUrl] = useState('')
  const [kind, setKind] = useState<CreateMaterialRequestKind>(CreateMaterialRequestKind.LINK)
  const create = useCreateCourseMaterial({
    mutation: {
      onSuccess: () => {
        setTitle('')
        setUrl('')
        return queryClient.invalidateQueries({ queryKey: getCourseMaterialsQueryKey(courseId) })
      },
    },
  })

  function submit(event: FormEvent) {
    event.preventDefault()
    create.mutate({ courseId, data: { title: title.trim(), url: url.trim(), kind } })
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-3 rounded-card bg-surface-muted p-4" aria-label="Новый материал">
      <div className="grid gap-3 sm:grid-cols-2">
        <Input aria-label="Название" placeholder="Название" required maxLength={200} value={title} onChange={(e) => setTitle(e.target.value)} />
        <Input aria-label="Ссылка" placeholder="https://…" type="url" required maxLength={2000} value={url} onChange={(e) => setUrl(e.target.value)} />
      </div>
      <div className="flex flex-wrap items-center gap-3">
        <fieldset className="flex gap-2">
          <legend className="sr-only">Тип</legend>
          {[
            { value: CreateMaterialRequestKind.LINK, label: 'Ссылка' },
            { value: CreateMaterialRequestKind.FILE, label: 'Файл' },
          ].map((o) => (
            <label
              key={o.value}
              className={cn(
                'cursor-pointer rounded-control px-3 py-2 text-sm font-medium',
                kind === o.value ? 'bg-primary-soft text-primary' : 'bg-surface',
              )}
            >
              <input type="radio" name="kind" className="sr-only" checked={kind === o.value} onChange={() => setKind(o.value)} />
              {o.label}
            </label>
          ))}
        </fieldset>
        <Button type="submit" className="ml-auto" disabled={create.isPending}>
          <Plus className="size-4" /> Добавить
        </Button>
      </div>
      {create.isError && (
        <p role="alert" className="text-sm text-danger">
          {problemMessage(create.error, 'Не удалось добавить материал')}
        </p>
      )}
    </form>
  )
}
