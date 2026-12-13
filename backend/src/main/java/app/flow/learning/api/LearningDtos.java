package app.flow.learning.api;

import app.flow.learning.application.CourseMaterialView;
import app.flow.learning.application.CourseView;
import app.flow.learning.application.GroupView;
import app.flow.learning.application.LessonView;
import app.flow.learning.application.RoomView;
import app.flow.learning.application.SubjectView;
import app.flow.learning.domain.LessonType;
import app.flow.learning.domain.MaterialKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.OffsetDateTime;

/**
 * Request and response records of the learning API, kept together because each is a few lines. Times are accepted
 * with an explicit offset ({@code 2026-05-20T10:00:00+06:00}) and returned in UTC.
 */
final class LearningDtos {

    private LearningDtos() {}

    // --- requests -------------------------------------------------------------------------------------------------

    record CreateGroupRequest(@NotBlank @Size(max = 20) String code) {}

    record RenameGroupRequest(@NotBlank @Size(max = 20) String code) {}

    record AssignCuratorRequest(@NotNull Long curatorId) {}

    record CreateSubjectRequest(@NotBlank @Size(max = 150) String name) {}

    record CreateRoomRequest(
            @NotBlank @Size(max = 20) String code, @Positive Integer capacity) {}

    record UpdateSubjectRequest(@NotBlank @Size(max = 150) String name) {}

    record UpdateRoomRequest(
            @NotBlank @Size(max = 20) String code, @Positive Integer capacity) {}

    record CreateCourseRequest(
            @NotNull Long groupId,
            @NotNull Long subjectId,
            @NotNull Long teacherId) {}

    record ReassignTeacherRequest(@NotNull Long teacherId) {}

    record CreateLessonRequest(
            @NotNull Long courseId,
            @NotNull Long roomId,
            @NotNull LessonType type,
            @NotNull OffsetDateTime startsAt,
            @NotNull OffsetDateTime endsAt,
            @Size(max = 200) String topic) {}

    /** {@code roomId} is optional: omit it to keep the current room. */
    record RescheduleLessonRequest(
            @NotNull OffsetDateTime startsAt, @NotNull OffsetDateTime endsAt, Long roomId) {}

    /** {@code lessonId} is optional: omit it to attach the material to the whole course. */
    record CreateMaterialRequest(
            @NotBlank @Size(max = 200) String title,
            @NotNull MaterialKind kind,
            @NotBlank @Size(max = 2000) String url,
            Long lessonId) {}

    // --- responses ------------------------------------------------------------------------------------------------

    record GroupResponse(Long id, String code, Long curatorId) {
        static GroupResponse from(GroupView v) {
            return new GroupResponse(v.id(), v.code(), v.curatorId());
        }
    }

    record SubjectResponse(Long id, String name) {
        static SubjectResponse from(SubjectView v) {
            return new SubjectResponse(v.id(), v.name());
        }
    }

    record RoomResponse(Long id, String code, Integer capacity) {
        static RoomResponse from(RoomView v) {
            return new RoomResponse(v.id(), v.code(), v.capacity());
        }
    }

    record CourseResponse(
            Long id,
            Long groupId,
            String groupCode,
            Long subjectId,
            String subjectName,
            Long teacherId,
            String teacherName) {
        static CourseResponse from(CourseView v) {
            return new CourseResponse(
                    v.id(), v.groupId(), v.groupCode(), v.subjectId(), v.subjectName(), v.teacherId(), v.teacherName());
        }
    }

    record LessonResponse(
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
        static LessonResponse from(LessonView v) {
            return new LessonResponse(
                    v.id(),
                    v.type(),
                    v.graded(),
                    v.startsAt(),
                    v.endsAt(),
                    v.topic(),
                    v.courseId(),
                    v.subjectName(),
                    v.groupId(),
                    v.groupCode(),
                    v.roomId(),
                    v.roomCode(),
                    v.teacherId(),
                    v.teacherName());
        }
    }

    /** {@code author} is the teacher's full name, ready to show. */
    record MaterialResponse(
            Long id,
            String title,
            MaterialKind kind,
            String url,
            Long lessonId,
            Instant createdAt,
            Long authorId,
            String author) {
        static MaterialResponse from(CourseMaterialView v) {
            return new MaterialResponse(
                    v.id(), v.title(), v.kind(), v.url(), v.lessonId(), v.createdAt(), v.authorId(), v.authorName());
        }
    }
}
