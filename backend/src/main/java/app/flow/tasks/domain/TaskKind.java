package app.flow.tasks.domain;

/** Kind of task; each value equals the {@code kind} discriminator of a {@link Task} subtype. */
public enum TaskKind {
    /** «Мои задачи»: a student's own task. */
    PERSONAL,
    /** «От преподавателя»: individual work for students of a course. */
    TEACHER,
    /** «Групповые»: team work of several students. */
    GROUP
}
