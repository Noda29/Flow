import { useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { CalendarCheck, Check, CheckCheck } from 'lucide-react'
import {
  getCourseAttendanceQueryKey,
  getLessonAttendanceQueryKey,
  useCourseAttendance,
  useLessonAttendance,
  useMarkLessonAttendance,
  useMyAttendance,
} from '@/api/generated/attendance/attendance'
import {
  AttendanceMarkRequestStatus,
  type AttendanceHistoryEntryResponse,
  type AttendanceSummaryResponse,
  type CourseAttendanceSummaryResponse,
  type CourseResponse,
  type StudentAttendanceResponse,
} from '@/api/generated/model'
import { useMyCourses } from '@/api/generated/schedule/schedule'
import { problemMessage } from '@/api/http'
import { useAuth } from '@/auth/use-auth'
import { EmptyState, QueryState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import {
  ATTENDANCE_STATUS,
  LESSON_TYPE_LABELS,
  attendanceTone,
  formatDayMonth,
  formatPercent,
  formatTime,
  type Tone,
} from '@/lib/format'
import { cn } from '@/lib/utils'
import { tr, useI18n } from '@/i18n/use-i18n'

type Status = AttendanceMarkRequestStatus
const STATUSES = Object.values(AttendanceMarkRequestStatus)

const BAR: Record<Tone, string> = {
  green: 'bg-success',
  orange: 'bg-accent-orange',
  red: 'bg-danger',
  gray: 'bg-muted-foreground',
  violet: 'bg-primary',
}

/**
 * «Посещаемость»: a student sees the own percentage per course and the lesson history;
 * the teacher of a course marks the group of a lesson; a curator reads the courses of the group.
 */
export function AttendanceTab() {
  const { role } = useAuth()
  const { t } = useI18n()
  return (
    <section className="flex flex-col gap-4">
      <h1 className="text-2xl font-bold">{t('attendance.title')}</h1>
      {role === 'STUDENT' ? <MyAttendance /> : <GroupAttendance />}
    </section>
  )
}

// --- student -------------------------------------------------------------------------------------------------------

function MyAttendance() {
  const query = useMyAttendance()
  const { t } = useI18n()
  const [courseId, setCourseId] = useState<number>()
  const [status, setStatus] = useState<string>('')

  return (
    <QueryState
      query={query}
      isEmpty={(data) => (data.courses ?? []).length === 0}
      empty={<EmptyState icon={<CalendarCheck className="size-6" />} title={t('attendance.noCourses')} />}
    >
      {(my) => {
        const courses = my.courses ?? []
        const history = (my.history ?? []).filter(
          (h) => (courseId === undefined || h.courseId === courseId) && (status === '' || h.status === status),
        )
        return (
          <>
            <SummaryCard title={t('attendance.overall')} summary={my.overall} />
            <ul className="grid gap-3 sm:grid-cols-2" aria-label={t('attendance.byCourse')}>
              {courses.map((c) => (
                <CourseCard
                  key={c.courseId}
                  course={c}
                  selected={c.courseId === courseId}
                  onSelect={() => setCourseId(c.courseId === courseId ? undefined : c.courseId)}
                />
              ))}
            </ul>

            <div className="flex flex-wrap items-center gap-3">
              <h2 className="mr-auto text-lg font-semibold">{t('attendance.history')}</h2>
              <select
                aria-label={t('attendance.course')}
                className="rounded-control bg-surface-muted px-3 py-2 text-sm"
                value={courseId ?? ''}
                onChange={(e) => setCourseId(e.target.value === '' ? undefined : Number(e.target.value))}
              >
                <option value="">{t('attendance.allCourses')}</option>
                {courses.map((c) => (
                  <option key={c.courseId} value={c.courseId}>
                    {c.subjectName}
                  </option>
                ))}
              </select>
              <select
                aria-label={t('attendance.status')}
                className="rounded-control bg-surface-muted px-3 py-2 text-sm"
                value={status}
                onChange={(e) => setStatus(e.target.value)}
              >
                <option value="">{t('attendance.allStatuses')}</option>
                {STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {ATTENDANCE_STATUS[s].label}
                  </option>
                ))}
              </select>
            </div>
            {history.length === 0 ? (
              <EmptyState
                icon={<CalendarCheck className="size-6" />}
                title={(my.history ?? []).length === 0 ? t('attendance.noMarks') : t('attendance.noMatches')}
              />
            ) : (
              <ul className="flex flex-col gap-2" aria-label={t('attendance.history')}>
                {history.map((h) => (
                  <HistoryRow key={h.lessonId} entry={h} />
                ))}
              </ul>
            )}
          </>
        )
      }}
    </QueryState>
  )
}

function SummaryCard({ title, summary }: { title: string; summary?: AttendanceSummaryResponse }) {
  const tone = attendanceTone(summary?.percent)
  useI18n()
  return (
    <div className="flex items-center gap-4 rounded-card bg-surface p-4 shadow-sm">
      <div className="min-w-0 flex-1">
        <p className="font-semibold">{title}</p>
        <p className="text-sm text-muted-foreground">{countsLine(summary)}</p>
      </div>
      <Badge tone={tone} className="px-4 py-2 text-lg">
        {formatPercent(summary?.percent)}
      </Badge>
    </div>
  )
}

function CourseCard({
  course,
  selected,
  onSelect,
}: {
  course: CourseAttendanceSummaryResponse
  selected: boolean
  onSelect: () => void
}) {
  const summary = course.summary
  useI18n()
  const tone = attendanceTone(summary?.percent)
  return (
    <li>
      <button
        type="button"
        aria-pressed={selected}
        onClick={onSelect}
        className={cn(
          'flex w-full flex-col gap-2 rounded-card bg-surface p-4 text-left shadow-sm transition-colors hover:bg-primary-soft',
          selected && 'ring-2 ring-primary',
        )}
      >
        <span className="flex items-start gap-3">
          <span className="min-w-0 flex-1">
            <span className="block font-semibold break-words">{course.subjectName}</span>
            {course.teacherName && <span className="block text-xs text-muted-foreground">{course.teacherName}</span>}
          </span>
          <Badge tone={tone}>{formatPercent(summary?.percent)}</Badge>
        </span>
        <PercentBar percent={summary?.percent} />
        <span className="text-xs text-muted-foreground">{countsLine(summary)}</span>
      </button>
    </li>
  )
}

function PercentBar({ percent }: { percent?: number | null }) {
  return (
    <span aria-hidden className="block h-2 w-full overflow-hidden rounded-full bg-primary-soft">
      <span className={cn('block h-full rounded-full', BAR[attendanceTone(percent)])} style={{ width: `${percent ?? 0}%` }} />
    </span>
  )
}

function HistoryRow({ entry }: { entry: AttendanceHistoryEntryResponse }) {
  useI18n()
  const style = entry.status ? ATTENDANCE_STATUS[entry.status] : undefined
  return (
    <li className="flex items-center gap-3 rounded-card bg-surface p-3 shadow-sm">
      <div className="min-w-0 flex-1">
        <p className="text-xs text-muted-foreground">
          {formatDayMonth(entry.startsAt)}, {formatTime(entry.startsAt)} · {LESSON_TYPE_LABELS[entry.type ?? ''] ?? entry.type}
        </p>
        <p className="font-medium break-words">{entry.subjectName}</p>
        {entry.note && <p className="text-xs text-muted-foreground">{entry.note}</p>}
      </div>
      {style && <Badge tone={style.tone}>{style.label}</Badge>}
    </li>
  )
}

function countsLine(summary?: AttendanceSummaryResponse): string {
  if (!summary?.total) return tr('attendance.noMarks')
  return tr('attendance.counts', {
    total: summary.total,
    late: summary.late ?? 0,
    excused: summary.excused ?? 0,
    absent: summary.absent ?? 0,
  })
}

// --- teacher and curator -------------------------------------------------------------------------------------------

function GroupAttendance() {
  const courses = useMyCourses()
  const { user } = useAuth()
  const { t } = useI18n()
  const [selectedId, setSelectedId] = useState<number>()

  return (
    <QueryState
      query={courses}
      isEmpty={(data) => data.length === 0}
      empty={<EmptyState icon={<CalendarCheck className="size-6" />} title={t('attendance.noCourses')} />}
    >
      {(list) => {
        const course = list.find((c) => c.id === selectedId) ?? list[0]
        const showGroup = new Set(list.map((c) => c.groupCode)).size > 1
        return (
          <>
            <div role="tablist" aria-label={t('attendance.course')} className="flex gap-2 overflow-x-auto pb-1">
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
            {/* Only the teacher of the course marks; a curator reads. The backend checks the same. */}
            <CourseAttendance key={course.id} course={course} canMark={user?.id !== undefined && user.id === course.teacherId} />
          </>
        )
      }}
    </QueryState>
  )
}

function CourseAttendance({ course, canMark }: { course: CourseResponse; canMark: boolean }) {
  const courseId = course.id!
  const query = useCourseAttendance(courseId)
  const { t } = useI18n()
  const [lessonId, setLessonId] = useState<number>()

  return (
    <QueryState
      query={query}
      isEmpty={(data) => (data.lessons ?? []).length === 0}
      empty={
        <EmptyState
          icon={<CalendarCheck className="size-6" />}
          title={t('attendance.noLessons')}
          description={t('attendance.noLessonsHint')}
        />
      }
    >
      {(data) => {
        const lessons = data.lessons ?? []
        const lesson = lessons.find((l) => l.lessonId === lessonId) ?? lessons[0]
        return (
          <div className="flex flex-col gap-4">
            <label className="flex flex-col gap-1 text-sm font-medium">
              {t('attendance.lesson')}
              <select
                className="rounded-control bg-surface-muted px-3 py-2"
                value={lesson.lessonId}
                onChange={(e) => setLessonId(Number(e.target.value))}
              >
                {lessons.map((l) => (
                  <option key={l.lessonId} value={l.lessonId}>
                    {formatDayMonth(l.startsAt)}, {formatTime(l.startsAt)} · {LESSON_TYPE_LABELS[l.type ?? ''] ?? l.type}
                    {l.topic ? ` · ${l.topic}` : ''} {t('attendance.marked', { n: l.markedCount ?? 0 })}
                  </option>
                ))}
              </select>
            </label>
            <LessonSheet key={lesson.lessonId} lessonId={lesson.lessonId!} courseId={courseId} canMark={canMark} />
            <StudentSummaries students={data.students ?? []} />
          </div>
        )
      }}
    </QueryState>
  )
}

function LessonSheet({ lessonId, courseId, canMark }: { lessonId: number; courseId: number; canMark: boolean }) {
  const queryClient = useQueryClient()
  const sheet = useLessonAttendance(lessonId)
  const { t } = useI18n()
  const [draft, setDraft] = useState<Record<number, Status>>({})
  const save = useMarkLessonAttendance({
    mutation: {
      onSuccess: () => {
        setDraft({})
        return Promise.all([
          queryClient.invalidateQueries({ queryKey: getLessonAttendanceQueryKey(lessonId) }),
          queryClient.invalidateQueries({ queryKey: getCourseAttendanceQueryKey(courseId) }),
        ])
      },
    },
  })
  const dirty = Object.keys(draft).length > 0

  return (
    <QueryState
      query={sheet}
      isEmpty={(data) => (data.students ?? []).length === 0}
      empty={<EmptyState title={t('attendance.noStudents')} />}
    >
      {(data) => {
        const students = data.students ?? []
        const statusOf = (id: number, saved?: Status) => draft[id] ?? saved
        return (
          <div className="flex flex-col gap-3 rounded-card bg-surface-muted p-3">
            <ul className="flex flex-col gap-2" aria-label={t('attendance.lessonStudents')}>
              {students.map((s) => {
                const current = statusOf(s.studentId!, s.status)
                return (
                  <li key={s.studentId} className="flex flex-wrap items-center gap-2 rounded-card bg-surface p-3 shadow-sm">
                    <span className="min-w-0 flex-1 font-medium break-words">{s.fullName}</span>
                    {canMark ? (
                      <div role="radiogroup" aria-label={s.fullName} className="flex flex-wrap gap-1">
                        {STATUSES.map((status) => (
                          <label
                            key={status}
                            className={cn(
                              'cursor-pointer rounded-control px-3 py-1.5 text-xs font-medium',
                              current === status ? 'bg-primary text-primary-foreground' : 'bg-surface-muted hover:bg-primary-soft',
                            )}
                          >
                            <input
                              type="radio"
                              className="sr-only"
                              name={`attendance-${lessonId}-${s.studentId}`}
                              checked={current === status}
                              disabled={save.isPending}
                              onChange={() => setDraft((d) => ({ ...d, [s.studentId!]: status }))}
                            />
                            {ATTENDANCE_STATUS[status].label}
                          </label>
                        ))}
                      </div>
                    ) : current ? (
                      <Badge tone={ATTENDANCE_STATUS[current].tone}>{ATTENDANCE_STATUS[current].label}</Badge>
                    ) : (
                      <Badge tone="gray">{t('attendance.notMarked')}</Badge>
                    )}
                  </li>
                )
              })}
            </ul>
            {canMark && (
              <div className="flex flex-wrap items-center justify-end gap-2">
                {save.isError && (
                  <p role="alert" className="mr-auto text-sm text-danger">
                    {problemMessage(save.error, t('attendance.saveError'))}
                  </p>
                )}
                {save.isSuccess && !dirty && (
                  <p role="status" className="mr-auto text-sm text-success">
                    {t('attendance.saved')}
                  </p>
                )}
                <Button
                  variant="soft"
                  disabled={save.isPending}
                  onClick={() =>
                    setDraft((d) => {
                      const next = { ...d }
                      for (const s of students) next[s.studentId!] ??= s.status ?? AttendanceMarkRequestStatus.PRESENT
                      return next
                    })
                  }
                >
                  <CheckCheck className="size-4" /> {t('attendance.allPresent')}
                </Button>
                <Button
                  disabled={!dirty || save.isPending}
                  onClick={() =>
                    save.mutate({
                      lessonId,
                      data: {
                        // Every marked student is sent with their note: a PUT replaces the note, so leaving it out
                        // would erase an earlier comment.
                        marks: students.flatMap((s) => {
                          const status = statusOf(s.studentId!, s.status)
                          return status ? [{ studentId: s.studentId!, status, note: s.note }] : []
                        }),
                      },
                    })
                  }
                >
                  <Check className="size-4" /> {t('action.save')}
                </Button>
              </div>
            )}
          </div>
        )
      }}
    </QueryState>
  )
}

function StudentSummaries({ students }: { students: StudentAttendanceResponse[] }) {
  const { t } = useI18n()
  if (students.length === 0) return null
  return (
    <div className="flex flex-col gap-2">
      <h2 className="text-lg font-semibold">{t('attendance.summaries')}</h2>
      <div className="overflow-x-auto">
        <table className="w-full min-w-[20rem] text-sm">
          <thead className="text-left text-xs text-muted-foreground">
            <tr>
              <th className="py-2 font-medium">{t('attendance.student')}</th>
              <th className="py-2 text-right font-medium">{t('attendance.absences')}</th>
              <th className="py-2 text-right font-medium">{t('attendance.lates')}</th>
              <th className="py-2 text-right font-medium">{t('attendance.percent')}</th>
            </tr>
          </thead>
          <tbody>
            {students.map((s) => (
              <tr key={s.studentId} className="border-t border-border">
                <td className="py-2 pr-2">{s.fullName}</td>
                <td className="py-2 text-right">{s.summary?.absent ?? 0}</td>
                <td className="py-2 text-right">{s.summary?.late ?? 0}</td>
                <td className="py-2 text-right">
                  <Badge tone={attendanceTone(s.summary?.percent)}>{formatPercent(s.summary?.percent)}</Badge>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}
