package app.flow.learning.api;

import app.flow.learning.application.AttendanceMarkCommand;
import app.flow.learning.application.AttendanceViews.CourseSheet;
import app.flow.learning.application.AttendanceViews.CourseSummary;
import app.flow.learning.application.AttendanceViews.HeldLesson;
import app.flow.learning.application.AttendanceViews.HistoryEntry;
import app.flow.learning.application.AttendanceViews.LessonSheet;
import app.flow.learning.application.AttendanceViews.MyAttendance;
import app.flow.learning.application.AttendanceViews.StudentMark;
import app.flow.learning.application.AttendanceViews.StudentSummary;
import app.flow.learning.domain.AttendanceStatus;
import app.flow.learning.domain.AttendanceSummary;
import app.flow.learning.domain.LessonType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/** Request and response records of the attendance API ("Посещаемость"). Times are returned in UTC. */
final class AttendanceDtos {

    private AttendanceDtos() {}

    // --- requests -------------------------------------------------------------------------------------------------

    /** Marks to create or update; students not listed keep their current marks. */
    record MarkAttendanceRequest(@NotNull @Size(max = 200) List<@Valid @NotNull AttendanceMarkRequest> marks) {

        List<AttendanceMarkCommand> toCommands() {
            return marks.stream()
                    .map(m -> new AttendanceMarkCommand(m.studentId(), m.status(), m.note()))
                    .toList();
        }
    }

    record AttendanceMarkRequest(
            @NotNull Long studentId,
            @NotNull AttendanceStatus status,
            @Size(max = 300) String note) {}

    // --- responses ------------------------------------------------------------------------------------------------

    /** {@code percent} = (present + late) / (total − excused) × 100; {@code null} while nothing countable is marked. */
    record AttendanceSummaryResponse(
            int total,
            int present,
            int late,
            int excused,
            int absent,

            @Schema(nullable = true, description = "Процент посещаемости 0..100, null — ещё нет отметок")
            Integer percent) {

        static AttendanceSummaryResponse from(AttendanceSummary s) {
            return new AttendanceSummaryResponse(
                    s.total(),
                    s.count(AttendanceStatus.PRESENT),
                    s.count(AttendanceStatus.LATE),
                    s.count(AttendanceStatus.EXCUSED),
                    s.count(AttendanceStatus.ABSENT),
                    s.percent());
        }
    }

    /** {@code status == null}: the student is not marked for this lesson yet. */
    record StudentMarkResponse(Long studentId, String fullName, AttendanceStatus status, String note) {
        static StudentMarkResponse from(StudentMark m) {
            return new StudentMarkResponse(m.studentId(), m.fullName(), m.status(), m.note());
        }
    }

    record LessonAttendanceResponse(
            Long lessonId,
            Long courseId,
            String subjectName,
            String groupCode,
            LessonType type,
            Instant startsAt,
            Instant endsAt,
            String topic,
            List<StudentMarkResponse> students) {

        static LessonAttendanceResponse from(LessonSheet s) {
            return new LessonAttendanceResponse(
                    s.lessonId(),
                    s.courseId(),
                    s.subjectName(),
                    s.groupCode(),
                    s.type(),
                    s.startsAt(),
                    s.endsAt(),
                    s.topic(),
                    s.students().stream().map(StudentMarkResponse::from).toList());
        }
    }

    record HeldLessonResponse(Long lessonId, LessonType type, Instant startsAt, String topic, int markedCount) {
        static HeldLessonResponse from(HeldLesson l) {
            return new HeldLessonResponse(l.lessonId(), l.type(), l.startsAt(), l.topic(), l.markedCount());
        }
    }

    record StudentAttendanceResponse(Long studentId, String fullName, AttendanceSummaryResponse summary) {
        static StudentAttendanceResponse from(StudentSummary s) {
            return new StudentAttendanceResponse(
                    s.studentId(), s.fullName(), AttendanceSummaryResponse.from(s.summary()));
        }
    }

    /** Lessons that have started (the latest first) and the summary of every student of the group. */
    record CourseAttendanceResponse(
            Long courseId,
            String subjectName,
            String groupCode,
            List<HeldLessonResponse> lessons,
            List<StudentAttendanceResponse> students) {

        static CourseAttendanceResponse from(CourseSheet s) {
            return new CourseAttendanceResponse(
                    s.courseId(),
                    s.subjectName(),
                    s.groupCode(),
                    s.lessons().stream().map(HeldLessonResponse::from).toList(),
                    s.students().stream().map(StudentAttendanceResponse::from).toList());
        }
    }

    record CourseAttendanceSummaryResponse(
            Long courseId, String subjectName, String teacherName, AttendanceSummaryResponse summary) {
        static CourseAttendanceSummaryResponse from(CourseSummary c) {
            return new CourseAttendanceSummaryResponse(
                    c.courseId(), c.subjectName(), c.teacherName(), AttendanceSummaryResponse.from(c.summary()));
        }
    }

    record AttendanceHistoryEntryResponse(
            Long lessonId,
            Long courseId,
            String subjectName,
            LessonType type,
            Instant startsAt,
            String topic,
            AttendanceStatus status,
            String note) {

        static AttendanceHistoryEntryResponse from(HistoryEntry e) {
            return new AttendanceHistoryEntryResponse(
                    e.lessonId(),
                    e.courseId(),
                    e.subjectName(),
                    e.type(),
                    e.startsAt(),
                    e.topic(),
                    e.status(),
                    e.note());
        }
    }

    /** Overall summary, one summary per course (by subject name) and the history of marked lessons (latest first). */
    record MyAttendanceResponse(
            AttendanceSummaryResponse overall,
            List<CourseAttendanceSummaryResponse> courses,
            List<AttendanceHistoryEntryResponse> history) {

        static MyAttendanceResponse from(MyAttendance my) {
            return new MyAttendanceResponse(
                    AttendanceSummaryResponse.from(my.overall()),
                    my.courses().stream()
                            .map(CourseAttendanceSummaryResponse::from)
                            .toList(),
                    my.history().stream()
                            .map(AttendanceHistoryEntryResponse::from)
                            .toList());
        }
    }
}
