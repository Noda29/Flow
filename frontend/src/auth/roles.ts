/** Roles as the backend sends them (`users.role` discriminator). */
export const ROLES = ['STUDENT', 'TEACHER', 'CURATOR', 'ADMIN'] as const
export type Role = (typeof ROLES)[number]

export function toRole(value: string | undefined): Role | undefined {
  return ROLES.find((r) => r === value)
}

export const ROLE_LABELS: Record<Role, string> = {
  STUDENT: 'Студент',
  TEACHER: 'Преподаватель',
  CURATOR: 'Куратор',
  ADMIN: 'Администратор',
}

/** Who sees which part of the app. The backend still checks access; this only hides useless UI. */
export const ACCESS = {
  learning: ['STUDENT', 'TEACHER', 'CURATOR'],
  progress: ['STUDENT'],
  payment: ['STUDENT'],
  // GET /api/courses/{id}/grades: the course teacher and the curator of the course's group (backend PR #27).
  grades: ['STUDENT', 'TEACHER', 'CURATOR'],
  // Attendance: a student sees their own (GET /api/attendance/my); the course teacher marks, the curator reads.
  attendance: ['STUDENT', 'TEACHER', 'CURATOR'],
  // Lite admin (issue #16): the backend still guards /api/admin/** with ROLE_ADMIN.
  admin: ['ADMIN'],
  // Tasks: students work on their own assignments, teachers author and review (TaskService).
  tasksMy: ['STUDENT'],
  tasksAuthored: ['TEACHER'],
  // «Помощник Флоу»: risks, plan and commands are computed for a student's assignments.
  assistant: ['STUDENT'],
  // «Радар рисков» inside the assistant page: a curator sees their groups, an administrator any group.
  riskRadar: ['CURATOR', 'ADMIN'],
} as const satisfies Record<string, readonly Role[]>

export function canAccess(role: Role | undefined, area: keyof typeof ACCESS): boolean {
  return role !== undefined && (ACCESS[area] as readonly Role[]).includes(role)
}
