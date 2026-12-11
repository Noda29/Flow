package app.flow.tasks.domain;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Factory: turns a {@link TaskKind} plus a {@link TaskDraft} into the matching {@link Task} subtype, with its
 * assignments. Each kind is registered once, so services never switch on the kind; a new kind is a new subclass plus
 * one line here.
 */
public class TaskFactory {

    private final Map<TaskKind, Function<TaskDraft, Task>> creators = new EnumMap<>(TaskKind.class);

    public TaskFactory() {
        creators.put(TaskKind.PERSONAL, draft -> {
            requireAbsent(draft.lessonId(), "lessonId", TaskKind.PERSONAL);
            requireAbsent(draft.studentIds(), "studentIds", TaskKind.PERSONAL);
            requireAbsent(draft.maxScore(), "maxScore", TaskKind.PERSONAL);
            requireAbsent(draft.weight(), "weight", TaskKind.PERSONAL);
            return new PersonalTask(
                    draft.title(),
                    draft.description(),
                    draft.authorId(),
                    draft.courseOfferingId(),
                    draft.deadline(),
                    draft.createdAt());
        });
        creators.put(
                TaskKind.TEACHER,
                draft -> new TeacherTask(
                        draft.title(),
                        draft.description(),
                        draft.authorId(),
                        draft.courseOfferingId(),
                        draft.lessonId(),
                        draft.deadline(),
                        draft.studentIds(),
                        draft.maxScore(),
                        draft.weight(),
                        draft.createdAt()));
        creators.put(TaskKind.GROUP, draft -> {
            requireAbsent(draft.lessonId(), "lessonId", TaskKind.GROUP);
            return new GroupTask(
                    draft.title(),
                    draft.description(),
                    draft.authorId(),
                    draft.courseOfferingId(),
                    draft.deadline(),
                    draft.studentIds(),
                    draft.maxScore(),
                    draft.weight(),
                    draft.createdAt());
        });
    }

    public Task create(TaskKind kind, TaskDraft draft) {
        Objects.requireNonNull(kind, "kind must not be null");
        Objects.requireNonNull(draft, "draft must not be null");
        Function<TaskDraft, Task> creator = creators.get(kind);
        if (creator == null) {
            throw new IllegalStateException("No creator registered for task kind " + kind);
        }
        return creator.apply(draft);
    }

    private static void requireAbsent(Object value, String field, TaskKind kind) {
        if (value != null) {
            throw new IllegalArgumentException(field + " is not allowed for a " + kind + " task");
        }
    }
}
