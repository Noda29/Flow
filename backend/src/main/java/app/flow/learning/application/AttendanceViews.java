package app.flow.learning.application;

import app.flow.learning.domain.AttendanceRecord;
import app.flow.learning.domain.AttendanceStatus;
import app.flow.learning.domain.AttendanceSummary;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonType;
import java.time.Instant;
import java.util.List;

/** Read models of the "Посещаемость" tab, kept together because each is a few lines. */
public final class AttendanceViews {

    private AttendanceViews() {}

    /** Attendance sheet of one lesson: every student of the group with their mark ({@code status == null}: not marked). */
    public record LessonSheet(
            Long lessonId,
            Long courseId,
            String subjectName,
            String groupCode,
            LessonType type,
            Instant startsAt,
            Instant endsAt,
            String topic,
            List<StudentMark> students) {

        static LessonSheet of(Lesson lesson, List<StudentMark> students) {
            return new LessonSheet(
                    lesson.getId(),
                    lesson.getCourse().getId(),
                    lesson.getCourse().getSubject().getName(),
                    lesson.getCourse().getGroup().getCode(),
                    lesson.type(),
                    lesson.getStartsAt(),
                    lesson.getEndsAt(),
                    lesson.getTopic(),
                    students);
        }
    }

    public record StudentMark(Long studentId, String fullName, AttendanceStatus status, String note) {}

    /** Attendance of a whole course: lessons held so far and the summary of every student. */
    public record CourseSheet(
            Long courseId,
            String subjectName,
            String groupCode,
            List<HeldLesson> lessons,
            List<StudentSummary> students) {}

    /** A lesson that has started, with the number of students already marked. */
    public record HeldLesson(Long lessonId, LessonType type, Instant startsAt, String topic, int markedCount) {

        static HeldLesson of(Lesson lesson, int markedCount) {
            return new HeldLesson(lesson.getId(), lesson.type(), lesson.getStartsAt(), lesson.getTopic(), markedCount);
        }
    }

    public record StudentSummary(Long studentId, String fullName, AttendanceSummary summary) {}

    /** "Моя посещаемость": overall summary, one summary per course and the lesson-by-lesson history. */
    public record MyAttendance(AttendanceSummary overall, List<CourseSummary> courses, List<HistoryEntry> history) {}

    public record CourseSummary(Long courseId, String subjectName, String teacherName, AttendanceSummary summary) {}

    /** One marked lesson of the student, the latest first. */
    public record HistoryEntry(
            Long lessonId,
            Long courseId,
            String subjectName,
            LessonType type,
            Instant startsAt,
            String topic,
            AttendanceStatus status,
            String note) {

        static HistoryEntry of(AttendanceRecord record) {
            Lesson lesson = record.getLesson();
            return new HistoryEntry(
                    lesson.getId(),
                    lesson.getCourse().getId(),
                    lesson.getCourse().getSubject().getName(),
                    lesson.type(),
                    lesson.getStartsAt(),
                    lesson.getTopic(),
                    record.getStatus(),
                    record.getNote());
        }
    }
}
