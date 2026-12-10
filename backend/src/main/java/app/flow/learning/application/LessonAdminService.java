package app.flow.learning.application;

import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonFactory;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.Room;
import app.flow.learning.domain.RoomRepository;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Timetable editing (ADMIN only). Double bookings are rejected by the EXCLUDE constraints; the service flushes
 * immediately so it can translate that into a readable 409.
 */
@Service
public class LessonAdminService {

    private final LessonRepository lessons;
    private final CourseOfferingRepository courses;
    private final RoomRepository rooms;
    private final StaffDirectory staff;
    private final Clock clock;
    private final LessonFactory lessonFactory = new LessonFactory();

    public LessonAdminService(
            LessonRepository lessons,
            CourseOfferingRepository courses,
            RoomRepository rooms,
            StaffDirectory staff,
            Clock clock) {
        this.lessons = lessons;
        this.courses = courses;
        this.rooms = rooms;
        this.staff = staff;
        this.clock = clock;
    }

    @Transactional
    public LessonView create(CreateLessonCommand command) {
        CourseOffering course = courses.findById(command.courseId())
                .orElseThrow(() -> new NotFoundException("Курс " + command.courseId() + " не найден"));
        Room room = requireRoom(command.roomId());
        Lesson lesson = lessonFactory.create(
                command.type(), course, room, command.startsAt(), command.endsAt(), command.topic(), clock.instant());
        return view(saveOrExplain(lesson));
    }

    /** Moves the lesson in time and, if {@code roomId} is given, to another room. */
    @Transactional
    public LessonView reschedule(Long lessonId, Instant startsAt, Instant endsAt, Long roomId) {
        Lesson lesson = requireLesson(lessonId);
        lesson.reschedule(startsAt, endsAt);
        if (roomId != null) {
            lesson.moveTo(requireRoom(roomId));
        }
        return view(saveOrExplain(lesson));
    }

    @Transactional
    public void delete(Long lessonId) {
        lessons.delete(requireLesson(lessonId));
    }

    private Lesson saveOrExplain(Lesson lesson) {
        try {
            return lessons.saveAndFlush(lesson);
        } catch (DataIntegrityViolationException ex) {
            throw ScheduleConflicts.translate(ex);
        }
    }

    private LessonView view(Lesson lesson) {
        Long teacherId = lesson.getCourse().getTeacherId();
        return LessonView.of(lesson, staff.namesOf(List.of(teacherId)).get(teacherId));
    }

    private Lesson requireLesson(Long id) {
        return lessons.findById(id).orElseThrow(() -> new NotFoundException("Занятие " + id + " не найдено"));
    }

    private Room requireRoom(Long id) {
        return rooms.findById(id).orElseThrow(() -> new NotFoundException("Аудитория " + id + " не найдена"));
    }
}
