package app.flow.learning.application;

import app.flow.learning.domain.CourseOffering;

/** Course with the names a screen needs; {@code teacherName} comes from the identity module. */
public record CourseView(
        Long id,
        Long groupId,
        String groupCode,
        Long subjectId,
        String subjectName,
        Long teacherId,
        String teacherName) {

    public static CourseView of(CourseOffering course, String teacherName) {
        return new CourseView(
                course.getId(),
                course.getGroup().getId(),
                course.getGroup().getCode(),
                course.getSubject().getId(),
                course.getSubject().getName(),
                course.getTeacherId(),
                teacherName);
    }
}
