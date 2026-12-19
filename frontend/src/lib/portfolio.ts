import type { CourseProgressResponse, FeedPostResponse, StudentTaskResponse } from '@/api/generated/model'
import { clampPercent } from './progress'

/**
 * «Портфолио» is assembled from data the student already has in FLOW (no new tables):
 * course results from /api/progress/courses, finished assignments from /api/tasks/my
 * and the student's own posts from /api/feed. These pure functions pick what to show.
 */

/** Courses with at least one graded result, best first. */
export function bestCourses(courses: CourseProgressResponse[], limit = 3): CourseProgressResponse[] {
  return courses
    .filter((c) => (c.done ?? 0) > 0 && c.myScorePercent !== undefined)
    .toSorted((a, b) => clampPercent(b.myScorePercent) - clampPercent(a.myScorePercent))
    .slice(0, limit)
}

/** Mean of the student's results over graded courses, 0–100; null when nothing is graded yet. */
export function averageScore(courses: CourseProgressResponse[]): number | null {
  const graded = courses.filter((c) => (c.done ?? 0) > 0 && c.myScorePercent !== undefined)
  if (graded.length === 0) return null
  return Math.round(graded.reduce((sum, c) => sum + clampPercent(c.myScorePercent), 0) / graded.length)
}

/** Share of the maximum score, 0–100, or null for an unscored task. */
export function scorePercent(task: StudentTaskResponse): number | null {
  if (task.score === undefined || !task.maxScore) return null
  return clampPercent((task.score / task.maxScore) * 100)
}

/**
 * Finished work worth showing: group projects and teacher assignments that are DONE
 * (personal to-dos are private). Highest score first, then the latest deadline.
 */
export function completedWorks(tasks: StudentTaskResponse[], limit = 6): StudentTaskResponse[] {
  return tasks
    .filter((t) => t.status === 'DONE' && (t.kind === 'GROUP' || t.kind === 'TEACHER'))
    .toSorted(
      (a, b) =>
        (scorePercent(b) ?? -1) - (scorePercent(a) ?? -1) || (b.deadline ?? '').localeCompare(a.deadline ?? ''),
    )
    .slice(0, limit)
}

/** The student's own posts, newest first. */
export function myPosts(posts: FeedPostResponse[], userId: number | undefined, limit = 5): FeedPostResponse[] {
  if (userId === undefined) return []
  return posts
    .filter((p) => p.authorId === userId)
    .toSorted((a, b) => (b.createdAt ?? '').localeCompare(a.createdAt ?? ''))
    .slice(0, limit)
}
