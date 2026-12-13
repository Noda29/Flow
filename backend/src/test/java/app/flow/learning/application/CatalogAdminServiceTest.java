package app.flow.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CatalogAdminServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private final SubjectRepository subjects = mock(SubjectRepository.class);
    private final RoomRepository rooms = mock(RoomRepository.class);
    private final CourseOfferingRepository courses = mock(CourseOfferingRepository.class);
    private final LessonRepository lessons = mock(LessonRepository.class);
    private final CatalogAdminService service =
            new CatalogAdminService(subjects, rooms, courses, lessons, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void should_throwConflictAndSaveNothing_when_subjectNameAlreadyExists() {
        when(subjects.existsByName("Базы данных")).thenReturn(true);

        assertThatThrownBy(() -> service.createSubject("  Базы данных "))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("«Базы данных» уже существует");
        verify(subjects, never()).save(any());
    }

    @Test
    void should_rejectAsInvalid_when_subjectNameMissing() {
        // No name, nothing to look up: the domain reports the invalid value (400), not a conflict.
        assertThatThrownBy(() -> service.createSubject(null)).isInstanceOf(IllegalArgumentException.class);
        verify(subjects, never()).existsByName(any());
    }

    @Test
    void should_throwConflictAndSaveNothing_when_roomCodeAlreadyExists() {
        when(rooms.existsByCode("LAB-3")).thenReturn(true);

        assertThatThrownBy(() -> service.createRoom(" LAB-3 ", 16)).isInstanceOf(ConflictException.class);
        verify(rooms, never()).save(any());
    }

    @Test
    void should_keepRoom_when_updatedWithoutCode() {
        Room room = new Room("209", 30, NOW);
        when(rooms.findById(1L)).thenReturn(Optional.of(room));

        assertThatThrownBy(() -> service.updateRoom(1L, null, 25)).isInstanceOf(IllegalArgumentException.class);
        verify(rooms, never()).existsByCodeAndIdNot(any(), any());
        assertThat(room.getCode()).isEqualTo("209");
        assertThat(room.getCapacity()).isEqualTo(30);
    }

    @Test
    void should_returnPageWithTotal_when_listingSubjectsAndRooms() {
        when(subjects.findPage(1, 2)).thenReturn(List.of(new Subject("ООП", NOW), new Subject("Матанализ", NOW)));
        when(subjects.count()).thenReturn(5L);
        when(rooms.findPage(0, 10)).thenReturn(List.of(new Room("101", null, NOW)));
        when(rooms.count()).thenReturn(1L);

        PageResult<SubjectView> subjectPage = service.listSubjects(1, 2);
        PageResult<RoomView> roomPage = service.listRooms(0, 10);

        assertThat(subjectPage.items()).extracting(SubjectView::name).containsExactly("ООП", "Матанализ");
        assertThat(subjectPage.total()).isEqualTo(5);
        assertThat(subjectPage.page()).isEqualTo(1);
        assertThat(roomPage.items()).extracting(RoomView::code).containsExactly("101");
        assertThat(roomPage.total()).isEqualTo(1);
    }

    @Test
    void should_renameSubject_when_nameFree() {
        when(subjects.findById(1L)).thenReturn(Optional.of(new Subject("UX", NOW)));

        assertThat(service.renameSubject(1L, " UX-UI ").name()).isEqualTo("UX-UI");
    }

    @Test
    void should_throwConflictAndKeepName_when_subjectNameTakenByAnother() {
        Subject subject = new Subject("UX", NOW);
        when(subjects.findById(1L)).thenReturn(Optional.of(subject));
        when(subjects.existsByNameAndIdNot("Типографика", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.renameSubject(1L, "Типографика")).isInstanceOf(ConflictException.class);
        assertThat(subject.getName()).isEqualTo("UX");
    }

    @Test
    void should_refuseSubjectDeletion_when_usedByCourses() {
        when(subjects.findById(1L)).thenReturn(Optional.of(new Subject("UX", NOW)));
        when(courses.existsBySubjectId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteSubject(1L)).isInstanceOf(ConflictException.class);
        verify(subjects, never()).delete(any());
    }

    @Test
    void should_deleteSubject_when_unused() {
        Subject subject = new Subject("UX", NOW);
        when(subjects.findById(1L)).thenReturn(Optional.of(subject));

        service.deleteSubject(1L);

        verify(subjects).delete(subject);
    }

    @Test
    void should_throwNotFound_when_subjectMissing() {
        when(subjects.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteSubject(9L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void should_updateRoom_when_codeFree() {
        when(rooms.findById(1L)).thenReturn(Optional.of(new Room("209", 30, NOW)));

        RoomView view = service.updateRoom(1L, "210", 25);

        assertThat(view.code()).isEqualTo("210");
        assertThat(view.capacity()).isEqualTo(25);
    }

    @Test
    void should_throwConflict_when_roomCodeTakenByAnother() {
        when(rooms.findById(1L)).thenReturn(Optional.of(new Room("209", 30, NOW)));
        when(rooms.existsByCodeAndIdNot("107", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.updateRoom(1L, " 107 ", 30)).isInstanceOf(ConflictException.class);
    }

    @Test
    void should_refuseRoomDeletion_when_roomHasLessons() {
        when(rooms.findById(1L)).thenReturn(Optional.of(new Room("209", 30, NOW)));
        when(lessons.existsByRoomId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteRoom(1L)).isInstanceOf(ConflictException.class);
        verify(rooms, never()).delete(any());
    }

    @Test
    void should_deleteRoom_when_noLessons() {
        Room room = new Room("209", 30, NOW);
        when(rooms.findById(1L)).thenReturn(Optional.of(room));

        service.deleteRoom(1L);

        verify(rooms).delete(room);
    }
}
