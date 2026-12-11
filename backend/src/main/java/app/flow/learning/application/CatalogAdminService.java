package app.flow.learning.application;

import app.flow.learning.domain.Room;
import app.flow.learning.domain.RoomRepository;
import app.flow.learning.domain.Subject;
import app.flow.learning.domain.SubjectRepository;
import app.flow.shared.application.PageResult;
import app.flow.shared.error.ConflictException;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reference data: subjects and rooms (ADMIN only). */
@Service
public class CatalogAdminService {

    private final SubjectRepository subjects;
    private final RoomRepository rooms;
    private final Clock clock;

    public CatalogAdminService(SubjectRepository subjects, RoomRepository rooms, Clock clock) {
        this.subjects = subjects;
        this.rooms = rooms;
        this.clock = clock;
    }

    @Transactional
    public SubjectView createSubject(String name) {
        if (name != null && subjects.existsByName(name.strip())) {
            throw new ConflictException("Предмет «" + name.strip() + "» уже существует");
        }
        return SubjectView.of(subjects.save(new Subject(name, clock.instant())));
    }

    @Transactional(readOnly = true)
    public PageResult<SubjectView> listSubjects(int page, int size) {
        return new PageResult<>(subjects.findPage(page, size), page, size, subjects.count()).map(SubjectView::of);
    }

    @Transactional
    public RoomView createRoom(String code, Integer capacity) {
        if (code != null && rooms.existsByCode(code.strip())) {
            throw new ConflictException("Аудитория " + code.strip() + " уже существует");
        }
        return RoomView.of(rooms.save(new Room(code, capacity, clock.instant())));
    }

    @Transactional(readOnly = true)
    public PageResult<RoomView> listRooms(int page, int size) {
        return new PageResult<>(rooms.findPage(page, size), page, size, rooms.count()).map(RoomView::of);
    }
}
