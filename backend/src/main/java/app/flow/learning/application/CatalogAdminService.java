package app.flow.learning.application;

import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.Room;
import app.flow.learning.domain.RoomRepository;
import app.flow.learning.domain.Subject;
import app.flow.learning.domain.SubjectRepository;
import app.flow.shared.application.PageResult;
import app.flow.shared.error.ConflictException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reference data: subjects and rooms (ADMIN only). Anything still used by courses or lessons cannot be deleted (the
 * FKs are ON DELETE RESTRICT); the checks here only turn the database refusal into a readable 409.
 */
@Service
public class CatalogAdminService {

    private final SubjectRepository subjects;
    private final RoomRepository rooms;
    private final CourseOfferingRepository courses;
    private final LessonRepository lessons;
    private final Clock clock;

    public CatalogAdminService(
            SubjectRepository subjects,
            RoomRepository rooms,
            CourseOfferingRepository courses,
            LessonRepository lessons,
            Clock clock) {
        this.subjects = subjects;
        this.rooms = rooms;
        this.courses = courses;
        this.lessons = lessons;
        this.clock = clock;
    }

    // --- subjects -------------------------------------------------------------------------------------------------

    @Transactional
    public SubjectView createSubject(String name) {
        if (name != null && subjects.existsByName(name.strip())) {
            throw subjectExists(name);
        }
        return SubjectView.of(subjects.save(new Subject(name, clock.instant())));
    }

    @Transactional
    public SubjectView renameSubject(Long subjectId, String name) {
        Subject subject = requireSubject(subjectId);
        if (name != null && subjects.existsByNameAndIdNot(name.strip(), subjectId)) {
            throw subjectExists(name);
        }
        subject.rename(name);
        return SubjectView.of(subject);
    }

    @Transactional
    public void deleteSubject(Long subjectId) {
        Subject subject = requireSubject(subjectId);
        if (courses.existsBySubjectId(subjectId)) {
            throw new ConflictException("Предмет «" + subject.getName() + "» изучается в курсах: сначала удалите их");
        }
        subjects.delete(subject);
    }

    @Transactional(readOnly = true)
    public PageResult<SubjectView> listSubjects(int page, int size) {
        return new PageResult<>(subjects.findPage(page, size), page, size, subjects.count()).map(SubjectView::of);
    }

    // --- rooms ----------------------------------------------------------------------------------------------------

    @Transactional
    public RoomView createRoom(String code, Integer capacity) {
        if (code != null && rooms.existsByCode(code.strip())) {
            throw roomExists(code);
        }
        return RoomView.of(rooms.save(new Room(code, capacity, clock.instant())));
    }

    /** Full replacement: {@code capacity == null} means "unknown". */
    @Transactional
    public RoomView updateRoom(Long roomId, String code, Integer capacity) {
        Room room = requireRoom(roomId);
        if (code != null && rooms.existsByCodeAndIdNot(code.strip(), roomId)) {
            throw roomExists(code);
        }
        room.update(code, capacity);
        return RoomView.of(room);
    }

    @Transactional
    public void deleteRoom(Long roomId) {
        Room room = requireRoom(roomId);
        if (lessons.existsByRoomId(roomId)) {
            throw new ConflictException("В аудитории " + room.getCode() + " есть занятия: сначала перенесите их");
        }
        rooms.delete(room);
    }

    @Transactional(readOnly = true)
    public PageResult<RoomView> listRooms(int page, int size) {
        return new PageResult<>(rooms.findPage(page, size), page, size, rooms.count()).map(RoomView::of);
    }

    // --- helpers --------------------------------------------------------------------------------------------------

    private Subject requireSubject(Long subjectId) {
        return subjects.findById(subjectId)
                .orElseThrow(() -> new NotFoundException("Предмет " + subjectId + " не найден"));
    }

    private Room requireRoom(Long roomId) {
        return rooms.findById(roomId).orElseThrow(() -> new NotFoundException("Аудитория " + roomId + " не найдена"));
    }

    private static ConflictException subjectExists(String name) {
        return new ConflictException("Предмет «" + name.strip() + "» уже существует");
    }

    private static ConflictException roomExists(String code) {
        return new ConflictException("Аудитория " + code.strip() + " уже существует");
    }
}
