package app.flow.learning.domain;

/** Lesson kind. Each name equals the {@code @DiscriminatorValue} of a {@link Lesson} subtype and {@code lessons.lesson_type}. */
public enum LessonType {
    LECTURE,
    PRACTICE,
    LAB_WORK,
    EXAM
}
