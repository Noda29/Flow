import type { StudentTaskResponse } from '@/api/generated/model'
import { averageScore, bestCourses, completedWorks, myPosts, scorePercent } from './portfolio'

describe('portfolio', () => {
  const courses = [
    { courseId: 1, subjectName: 'Базы данных', done: 4, total: 5, myScorePercent: 92 },
    { courseId: 2, subjectName: 'ООП', done: 3, total: 5, myScorePercent: 120 },
    { courseId: 3, subjectName: 'Английский', done: 0, total: 2, myScorePercent: 0 },
    { courseId: 4, subjectName: 'Сети', done: 2, total: 4, myScorePercent: 61 },
    { courseId: 5, subjectName: 'Физра', done: 1, total: 1, myScorePercent: 75 },
  ]

  it('should_pick_best_graded_courses_when_some_are_not_graded', () => {
    expect(bestCourses(courses).map((c) => c.subjectName)).toEqual(['ООП', 'Базы данных', 'Физра'])
  })

  it('should_average_only_graded_courses_and_clamp_to_100_when_score_is_computed', () => {
    // (100 + 92 + 61 + 75) / 4 = 82
    expect(averageScore(courses)).toBe(82)
    expect(averageScore([{ done: 0, myScorePercent: 0 }])).toBeNull()
  })

  it('should_return_null_score_when_task_has_no_max_score', () => {
    expect(scorePercent({ score: 8, maxScore: 10 })).toBe(80)
    expect(scorePercent({ score: 8 })).toBeNull()
    expect(scorePercent({ maxScore: 10 })).toBeNull()
  })

  it('should_keep_only_done_group_and_teacher_tasks_best_first_when_works_are_listed', () => {
    const tasks: StudentTaskResponse[] = [
      { taskId: 1, kind: 'TEACHER', status: 'DONE', score: 7, maxScore: 10, deadline: '2026-11-01T10:00:00Z' },
      { taskId: 2, kind: 'GROUP', status: 'DONE', score: 10, maxScore: 10, deadline: '2026-10-01T10:00:00Z' },
      { taskId: 3, kind: 'PERSONAL', status: 'DONE' },
      { taskId: 4, kind: 'TEACHER', status: 'SUBMITTED', score: 9, maxScore: 10 },
      { taskId: 5, kind: 'GROUP', status: 'DONE', deadline: '2026-12-01T10:00:00Z' },
      { taskId: 6, kind: 'TEACHER', status: 'DONE', deadline: '2026-12-05T10:00:00Z' },
    ]
    expect(completedWorks(tasks).map((t) => t.taskId)).toEqual([2, 1, 6, 5])
  })

  it('should_return_own_posts_newest_first_when_feed_has_other_authors', () => {
    const posts = [
      { id: 1, authorId: 7, createdAt: '2026-12-01T10:00:00Z' },
      { id: 2, authorId: 12, createdAt: '2026-11-01T10:00:00Z' },
      { id: 3, authorId: 12, createdAt: '2026-12-10T10:00:00Z' },
    ]
    expect(myPosts(posts, 12).map((p) => p.id)).toEqual([3, 2])
    expect(myPosts(posts, undefined)).toEqual([])
  })
})
