package app.flow.learning.application;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.AttendanceViews.CourseSheet;
import app.flow.learning.application.AttendanceViews.CourseSummary;
import app.flow.learning.application.AttendanceViews.HeldLesson;
import app.flow.learning.application.AttendanceViews.HistoryEntry;
import app.flow.learning.application.AttendanceViews.LessonSheet;
import app.flow.learning.application.AttendanceViews.MyAttendance;
import app.flow.learning.application.AttendanceViews.StudentMark;
import app.flow.learning.application.AttendanceViews.StudentSummary;
import app.flow.learning.application.schedule.CourseAccessGuard;
import app.flow.learning.domain.AttendanceRecord;
import app.flow.learning.domain.AttendanceRepository;
import app.flow.learning.domain.AttendanceStatus;
import app.flow.learning.domain.AttendanceSummary;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Attendance ("Посещаемость" tab). Order of checks in every method: unknown lesson/course → 404, no access → 403,
 * then the request itself (invalid data → 400).
 *
 * <p>Who may do what: the teacher of the course marks; the teacher, the curator of the group and an administrator
 * read the whole group (the per-role rules live in {@link CourseAccessGuard}); a student reads only their own
 * attendance. Percentages are never stored: {@link AttendanceSummary} computes them from the marks on every read.
 */
@Service
public class AttendanceService {

    /** Alphabetical by name; students whose name is unknown go last, then by id so the order is stable. */
    private static final Comparator<StudentMark> BY_NAME = Comparator.comparing(
                    StudentMark::fullName, Comparator.nullsLast(Comparator.<String>naturalOrder()))
            .thenComparing(StudentMark::studentId);

    private final AttendanceRepository attendance;
    private final LessonRepository lessons;
    private final CourseOfferingRepository courses;
    private final CourseAccessGuard access;
    private final StaffDirectory staff;
    private final Clock clock;

    public AttendanceService(
            AttendanceRepository attendance,
            LessonRepository lessons,
            CourseOfferingRepository courses,
            CourseAccessGuard access,
            StaffDirectory staff,
            Clock clock) {
        this.attendance = attendance;
        this.lessons = lessons;
        this.courses = courses;
        this.access = access;
        this.staff = staff;
        this.clock = clock;
    }

    /** Sheet of one lesson for the teacher of the course, the curator of the group or an administrator. */
    @Transactional(readOnly = true)
    public LessonSheet lessonSheet(Long viewerId, Long lessonId) {
        Lesson lesson = requireLesson(lessonId);
        // Role and group come from the database, not the token (same rule as the schedule).
        access.requireGroupRecordsReader(staff.user(viewerId), lesson.getCourse());
        return sheetOf(lesson);
    }

    /**
     * Creates or updates the marks of the listed students (upsert); students not listed keep their marks. Sending the
     * same request twice leaves the same state: one row per student, unchanged values are not even updated.
     */
    @Transactional
    public LessonSheet mark(Long viewerId, Long lessonId, List<AttendanceMarkCommand> marks) {
        Lesson lesson = requireLesson(lessonId);
        access.requireTeacher(viewerId, lesson.getCourse());
        requireStudentsOfGroup(lesson, marks);

        Instant now = clock.instant();
        Map<Long, AttendanceRecord> existing = attendance.findByLessonId(lessonId).stream()
                .collect(Collectors.toMap(AttendanceRecord::getStudentId, Function.identity()));
        List<AttendanceRecord> created = new ArrayList<>();
        for (AttendanceMarkCommand mark : marks) {
            AttendanceRecord record = existing.get(mark.studentId());
            if (record == null) {
                created.add(new AttendanceRecord(lesson, mark.studentId(), mark.status(), mark.note(), viewerId, now));
            } else {
                record.remark(mark.status(), mark.note(), viewerId, now);
            }
        }
        // Flushes the new rows and the dirty remarked ones; a parallel first mark of the same student → 409.
        attendance.saveAllAndFlush(created);
        return sheetOf(lesson);
    }

    /** Lessons held so far and the summary of every student, for the same readers as {@link #lessonSheet}. */
    @Transactional(readOnly = true)
    public CourseSheet courseSheet(Long viewerId, Long courseId) {
        CourseOffering course =
                courses.findById(courseId).orElseThrow(() -> new NotFoundException("Курс " + courseId + " не найден"));
        access.requireGroupRecordsReader(staff.user(viewerId), course);

        List<AttendanceRecord> marks = attendance.findByCourseId(courseId);
        Map<Long, Integer> markedPerLesson = new HashMap<>();
        Map<Long, List<AttendanceStatus>> statusesPerStudent = new HashMap<>();
        for (AttendanceRecord mark : marks) {
            markedPerLesson.merge(mark.getLesson().getId(), 1, Integer::sum);
            statusesPerStudent
                    .computeIfAbsent(mark.getStudentId(), id -> new ArrayList<>())
                    .add(mark.getStatus());
        }

        List<HeldLesson> held = lessons.findStartedForCourse(courseId, clock.instant()).stream()
                .map(lesson -> HeldLesson.of(lesson, markedPerLesson.getOrDefault(lesson.getId(), 0)))
                .toList();
        Set<Long> studentIds = studentsOf(course.getGroup().getId(), statusesPerStudent.keySet());
        Map<Long, String> names = namesOf(studentIds);
        List<StudentSummary> students = studentIds.stream()
                .map(id -> new StudentSummary(
                        id, names.get(id), AttendanceSummary.of(statusesPerStudent.getOrDefault(id, List.of()))))
                .sorted(Comparator.comparing(
                                StudentSummary::fullName, Comparator.nullsLast(Comparator.<String>naturalOrder()))
                        .thenComparing(StudentSummary::studentId))
                .toList();
        return new CourseSheet(
                courseId, course.getSubject().getName(), course.getGroup().getCode(), held, students);
    }

    /**
     * The student's own attendance: every course of their group (even without marks yet), plus courses of a former
     * group that still have marks, and the history of marked lessons.
     */
    @Transactional(readOnly = true)
    public MyAttendance my(Long viewerId) {
        UserView viewer = staff.user(viewerId);
        if (viewer.role() != Role.STUDENT) {
            throw new ForbiddenException("Посещаемость ведётся только для студентов");
        }

        List<AttendanceRecord> history = attendance.findByStudentId(viewerId);
        Map<Long, CourseOffering> shown = new LinkedHashMap<>();
        courses.findByGroupIds(Set.of(viewer.groupId())).forEach(c -> shown.put(c.getId(), c));
        Map<Long, List<AttendanceStatus>> statusesPerCourse = new HashMap<>();
        for (AttendanceRecord record : history) {
            CourseOffering course = record.getLesson().getCourse();
            shown.putIfAbsent(course.getId(), course);
            statusesPerCourse
                    .computeIfAbsent(course.getId(), id -> new ArrayList<>())
                    .add(record.getStatus());
        }

        Map<Long, String> teacherNames =
                namesOf(StaffDirectory.teacherIds(shown.values(), CourseOffering::getTeacherId));
        List<CourseSummary> perCourse = shown.values().stream()
                .map(c -> new CourseSummary(
                        c.getId(),
                        c.getSubject().getName(),
                        teacherNames.get(c.getTeacherId()),
                        AttendanceSummary.of(statusesPerCourse.getOrDefault(c.getId(), List.of()))))
                .sorted(Comparator.comparing(CourseSummary::subjectName))
                .toList();
        AttendanceSummary overall = AttendanceSummary.of(
                history.stream().map(AttendanceRecord::getStatus).toList());
        return new MyAttendance(
                overall, perCourse, history.stream().map(HistoryEntry::of).toList());
    }

    private LessonSheet sheetOf(Lesson lesson) {
        Map<Long, AttendanceRecord> marks = attendance.findByLessonId(lesson.getId()).stream()
                .collect(Collectors.toMap(AttendanceRecord::getStudentId, Function.identity()));
        Set<Long> studentIds = studentsOf(lesson.getGroupId(), marks.keySet());
        Map<Long, String> names = namesOf(studentIds);
        List<StudentMark> rows = studentIds.stream()
                .map(id -> {
                    AttendanceRecord mark = marks.get(id);
                    return mark == null
                            ? new StudentMark(id, names.get(id), null, null)
                            : new StudentMark(id, names.get(id), mark.getStatus(), mark.getNote());
                })
                .sorted(BY_NAME)
                .toList();
        return LessonSheet.of(lesson, rows);
    }

    // Students of the group now, plus anyone already marked (a student moved to another group keeps their history).
    private Set<Long> studentsOf(Long groupId, Set<Long> marked) {
        Set<Long> ids = new LinkedHashSet<>(staff.studentIdsOfGroup(groupId));
        ids.addAll(marked);
        return ids;
    }

    private Map<Long, String> namesOf(Set<Long> userIds) {
        return userIds.isEmpty() ? Map.of() : staff.namesOf(userIds);
    }

    // Students live in identity, so "belongs to the lesson's group" is checked here, not by the entity or a FK.
    private void requireStudentsOfGroup(Lesson lesson, List<AttendanceMarkCommand> marks) {
        Set<Long> group = Set.copyOf(staff.studentIdsOfGroup(lesson.getGroupId()));
        Set<Long> seen = new HashSet<>();
        for (AttendanceMarkCommand mark : marks) {
            if (!seen.add(mark.studentId())) {
                throw new IllegalArgumentException("Студент " + mark.studentId() + " указан дважды");
            }
            if (!group.contains(mark.studentId())) {
                throw new IllegalArgumentException("Студент " + mark.studentId() + " не учится в группе этого занятия");
            }
        }
    }

    private Lesson requireLesson(Long lessonId) {
        return lessons.findById(lessonId)
                .orElseThrow(() -> new NotFoundException("Занятие " + lessonId + " не найдено"));
    }
}
