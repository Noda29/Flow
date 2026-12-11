package app.flow.learning.application;

import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonType;
import java.time.Instant;

/** One schedule card: everything the "Расписание" screen shows for a lesson. */
public record LessonView(
        Long id,
        LessonType type,
        boolean graded,
        Instant startsAt,
        Instant endsAt,
        String topic,
        Long courseId,
        String subjectName,
        Long groupId,
        String groupCode,
        Long roomId,
        String roomCode,
        Long teacherId,
        String teacherName) {

    public static LessonView of(Lesson lesson, String teacherName) {
        return new LessonView(
                lesson.getId(),
                lesson.type(),
                lesson.isGraded(),
                lesson.getStartsAt(),
                lesson.getEndsAt(),
                lesson.getTopic(),
                lesson.getCourse().getId(),
                lesson.getCourse().getSubject().getName(),
                lesson.getCourse().getGroup().getId(),
                lesson.getCourse().getGroup().getCode(),
                lesson.getRoom().getId(),
                lesson.getRoom().getCode(),
                lesson.getCourse().getTeacherId(),
                teacherName);
    }
}
