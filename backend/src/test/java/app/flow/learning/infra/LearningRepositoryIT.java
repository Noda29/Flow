package app.flow.learning.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.IntegrationTest;
import app.flow.identity.domain.Curator;
import app.flow.identity.domain.Student;
import app.flow.identity.domain.Teacher;
import app.flow.identity.domain.UserRepository;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.ExamLesson;
import app.flow.learning.domain.LabWork;
import app.flow.learning.domain.Lecture;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.Practice;
import app.flow.learning.domain.Room;
import app.flow.learning.domain.RoomRepository;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.learning.domain.Subject;
import app.flow.learning.domain.SubjectRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceUnitUtil;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class LearningRepositoryIT {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Instant DAY = Instant.parse("2026-05-19T18:00:00Z"); // 2026-05-20 00:00 in Asia/Bishkek
    private static final Instant NEXT_DAY = DAY.plus(Duration.ofDays(1));

    private final StudyGroupRepository groups;
    private final SubjectRepository subjects;
    private final RoomRepository rooms;
    private final CourseOfferingRepository courses;
    private final LessonRepository lessons;
    private final UserRepository users;
    private final EntityManager entityManager;

    private StudyGroup groupA;
    private StudyGroup groupB;
    private Teacher teacher1;
    private Teacher teacher2;
    private Room room209;
    private Room room107;
    private CourseOffering typographyA;
    private CourseOffering uxB;

    @Autowired
    LearningRepositoryIT(
            StudyGroupRepository groups,
            SubjectRepository subjects,
            RoomRepository rooms,
            CourseOfferingRepository courses,
            LessonRepository lessons,
            UserRepository users,
            EntityManager entityManager) {
        this.groups = groups;
        this.subjects = subjects;
        this.rooms = rooms;
        this.courses = courses;
        this.lessons = lessons;
        this.users = users;
        this.entityManager = entityManager;
    }

    @BeforeEach
    void seed() {
        groupA = groups.save(new StudyGroup("D-23-2", NOW));
        groupB = groups.save(new StudyGroup("D-23-1", NOW));
        teacher1 = users.save(new Teacher("t1@flow.kg", "$2a$10$x", "Шамилова Аяна", "Кафедра дизайна", NOW));
        teacher2 = users.save(new Teacher("t2@flow.kg", "$2a$10$x", "Данияров Азамат", "Кафедра ИТ", NOW));
        room209 = rooms.save(new Room("209", 30, NOW));
        room107 = rooms.save(new Room("107", null, NOW));
        Subject typography = subjects.save(new Subject("Типографика", NOW));
        Subject ux = subjects.save(new Subject("UX-UI", NOW));
        typographyA = courses.save(new CourseOffering(groupA, typography, teacher1.getId(), NOW));
        uxB = courses.save(new CourseOffering(groupB, ux, teacher2.getId(), NOW));
    }

    @Test
    void should_loadEachLessonSubtypeAsItsOwnClass_when_reloaded() {
        Long lecture = lesson(new Lecture(typographyA, room209, at(0, 10), at(0, 11), null, NOW));
        Long practice = lesson(new Practice(typographyA, room209, at(0, 12), at(0, 13), null, NOW));
        Long lab = lesson(new LabWork(typographyA, room209, at(0, 14), at(0, 16), null, NOW));
        Long exam = lesson(new ExamLesson(typographyA, room209, at(1, 10), at(1, 13), "Итоговый", NOW));
        flushAndClear();

        assertThat(lessons.findById(lecture)).get().isInstanceOf(Lecture.class);
        assertThat(lessons.findById(practice)).get().isInstanceOf(Practice.class);
        assertThat(lessons.findById(lab)).get().isInstanceOf(LabWork.class);
        assertThat(lessons.findById(exam)).get().isInstanceOfSatisfying(ExamLesson.class, e -> {
            assertThat(e.isGraded()).isTrue();
            assertThat(e.getTopic()).isEqualTo("Итоговый");
            assertThat(e.getGroupId()).isEqualTo(groupA.getId());
            assertThat(e.getTeacherId()).isEqualTo(teacher1.getId());
        });
    }

    @Test
    void should_returnOnlyLessonsOverlappingPeriodInOrder_when_queryingGroups() {
        Long late = lesson(new Practice(typographyA, room209, at(0, 14), at(0, 15), null, NOW));
        Long early = lesson(new Lecture(typographyA, room209, at(0, 10), at(0, 11), null, NOW));
        lesson(new Lecture(typographyA, room209, at(1, 10), at(1, 11), null, NOW)); // next day
        lesson(new Lecture(uxB, room107, at(0, 10), at(0, 11), null, NOW)); // other group
        // Ends exactly at the start of the period: half-open, so not included.
        lesson(new Lecture(typographyA, room209, DAY.minus(Duration.ofHours(1)), DAY, null, NOW));
        flushAndClear();

        List<Lesson> found = lessons.findForGroupsInPeriod(List.of(groupA.getId()), DAY, NEXT_DAY);

        assertThat(found).extracting(Lesson::getId).containsExactly(early, late);
    }

    @Test
    void should_fetchCourseSubjectGroupAndRoom_when_queryingPeriod() {
        lesson(new Lecture(typographyA, room209, at(0, 10), at(0, 11), null, NOW));
        flushAndClear();

        Lesson found = lessons.findForGroupsInPeriod(List.of(groupA.getId()), DAY, NEXT_DAY)
                .getFirst();

        PersistenceUnitUtil util = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
        assertThat(util.isLoaded(found, "course")).isTrue();
        assertThat(util.isLoaded(found, "room")).isTrue();
        assertThat(util.isLoaded(found.getCourse(), "subject")).isTrue();
        assertThat(util.isLoaded(found.getCourse(), "group")).isTrue();
    }

    @Test
    void should_returnEmpty_when_noGroupsGiven() {
        assertThat(lessons.findForGroupsInPeriod(List.of(), DAY, NEXT_DAY)).isEmpty();
        assertThat(courses.findByGroupIds(List.of())).isEmpty();
    }

    @Test
    void should_returnOnlyOwnLessons_when_queryingTeacher() {
        Long own = lesson(new Lecture(uxB, room107, at(0, 10), at(0, 11), null, NOW));
        lesson(new Lecture(typographyA, room209, at(0, 12), at(0, 13), null, NOW));
        flushAndClear();

        assertThat(lessons.findForTeacherInPeriod(teacher2.getId(), DAY, NEXT_DAY))
                .extracting(Lesson::getId)
                .containsExactly(own);
    }

    @Test
    void should_failInsideSave_when_roomDoubleBooked() {
        lesson(new Lecture(typographyA, room209, at(0, 10), at(0, 11), null, NOW));

        Lesson clash = new Practice(uxB, room209, at(0, 10).plus(Duration.ofMinutes(30)), at(0, 12), null, NOW);

        assertThatThrownBy(() -> lessons.saveAndFlush(clash))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ex_lessons_room_overlap");
    }

    @Test
    void should_moveLessonsToNewTeacher_when_courseReassigned() {
        Long id = lesson(new Lecture(typographyA, room209, at(0, 10), at(0, 11), null, NOW));

        typographyA.reassignTo(teacher2.getId());
        flushAndClear();

        assertThat(lessons.findById(id)).get().extracting(Lesson::getTeacherId).isEqualTo(teacher2.getId());
    }

    @Test
    void should_removeLesson_when_deleted() {
        Long id = lesson(new Lecture(typographyA, room209, at(0, 10), at(0, 11), null, NOW));

        lessons.delete(lessons.findById(id).orElseThrow());
        flushAndClear();

        assertThat(lessons.findById(id)).isEmpty();
    }

    @Test
    void should_answerCourseQueries_when_coursesExist() {
        flushAndClear();

        assertThat(courses.existsByGroupAndSubject(
                        groupA.getId(), typographyA.getSubject().getId()))
                .isTrue();
        assertThat(courses.existsByGroupAndSubject(
                        groupB.getId(), typographyA.getSubject().getId()))
                .isFalse();
        assertThat(courses.findByTeacherId(teacher1.getId()))
                .extracting(CourseOffering::getId)
                .containsExactly(typographyA.getId());
        // Ordered by group code: D-23-1 before D-23-2.
        assertThat(courses.findByGroupIds(List.of(groupA.getId(), groupB.getId())))
                .extracting(CourseOffering::getId)
                .containsExactly(uxB.getId(), typographyA.getId());
        assertThat(courses.findPage(0, 1)).extracting(CourseOffering::getId).containsExactly(uxB.getId());
        assertThat(courses.count()).isEqualTo(2);
    }

    @Test
    void should_loadCoursesByIdsWithGroupAndSubject_when_askedInBatch() {
        flushAndClear();

        List<CourseOffering> found = courses.findByIds(List.of(uxB.getId(), typographyA.getId(), -1L));

        assertThat(found).extracting(CourseOffering::getId).containsExactly(typographyA.getId(), uxB.getId());
        PersistenceUnitUtil util = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
        assertThat(util.isLoaded(found.getFirst(), "group")).isTrue();
        assertThat(util.isLoaded(found.getFirst(), "subject")).isTrue();
        assertThat(courses.findByIds(List.of())).isEmpty();
    }

    @Test
    void should_answerGroupQueries_when_groupsExist() {
        Curator curator = users.save(new Curator("c@flow.kg", "$2a$10$x", "Куратор", null, NOW));
        groupA.assignCurator(curator.getId());
        flushAndClear();

        assertThat(groups.existsByCode("D-23-2")).isTrue();
        assertThat(groups.existsByCode("D-99-9")).isFalse();
        assertThat(groups.findPage(0, 10)).extracting(StudyGroup::getCode).containsExactly("D-23-1", "D-23-2");
        assertThat(groups.findByCuratorId(curator.getId()))
                .extracting(StudyGroup::getId)
                .containsExactly(groupA.getId());
    }

    @Test
    void should_answerGroupDeletionChecks_when_groupsHaveStudentsOrCourses() {
        StudyGroup empty = groups.save(new StudyGroup("D-99-9", NOW));
        users.save(new Student("s@flow.kg", "$2a$10$x", "Студент", groupA.getId(), NOW));
        flushAndClear();

        assertThat(groups.existsByCodeAndIdNot("D-23-2", groupA.getId())).isFalse();
        assertThat(groups.existsByCodeAndIdNot("D-23-2", empty.getId())).isTrue();
        assertThat(courses.existsByGroupId(groupA.getId())).isTrue();
        assertThat(courses.existsByGroupId(empty.getId())).isFalse();
        assertThat(users.existsStudentInGroup(groupA.getId())).isTrue();
        assertThat(users.existsStudentInGroup(empty.getId())).isFalse();

        groups.delete(groups.findById(empty.getId()).orElseThrow());
        flushAndClear();
        assertThat(groups.existsById(empty.getId())).isFalse();
    }

    @Test
    void should_answerSubjectAndRoomQueries_when_theyExist() {
        assertThat(subjects.existsByName("UX-UI")).isTrue();
        // Latin sorts before Cyrillic in PostgreSQL (both in C.UTF-8 and ru_RU collations).
        assertThat(subjects.findPage(0, 10)).extracting(Subject::getName).containsExactly("UX-UI", "Типографика");
        assertThat(rooms.existsByCode("209")).isTrue();
        assertThat(rooms.findPage(0, 10)).extracting(Room::getCode).containsExactly("107", "209");
    }

    @Test
    void should_answerCatalogDeletionChecks_when_subjectsAndRoomsUsed() {
        Subject unused = subjects.save(new Subject("Черчение", NOW));
        lesson(new Lecture(typographyA, room209, at(0, 10), at(0, 11), null, NOW));
        flushAndClear();

        assertThat(subjects.existsByNameAndIdNot("UX-UI", uxB.getSubject().getId()))
                .isFalse();
        assertThat(subjects.existsByNameAndIdNot("UX-UI", unused.getId())).isTrue();
        assertThat(courses.existsBySubjectId(uxB.getSubject().getId())).isTrue();
        assertThat(courses.existsBySubjectId(unused.getId())).isFalse();
        assertThat(rooms.existsByCodeAndIdNot("209", room209.getId())).isFalse();
        assertThat(rooms.existsByCodeAndIdNot("209", room107.getId())).isTrue();
        assertThat(lessons.existsByRoomId(room209.getId())).isTrue();
        assertThat(lessons.existsByRoomId(room107.getId())).isFalse();
        assertThat(lessons.existsByCourseId(typographyA.getId())).isTrue();
        assertThat(lessons.existsByCourseId(uxB.getId())).isFalse();

        subjects.delete(subjects.findById(unused.getId()).orElseThrow());
        rooms.delete(rooms.findById(room107.getId()).orElseThrow());
        flushAndClear();
        assertThat(subjects.findById(unused.getId())).isEmpty();
        assertThat(rooms.findById(room107.getId())).isEmpty();
    }

    private Long lesson(Lesson lesson) {
        return lessons.saveAndFlush(lesson).getId();
    }

    /** Local time in Asia/Bishkek (UTC+6) on DAY + dayOffset. */
    private static Instant at(int dayOffset, int hour) {
        return DAY.plus(Duration.ofDays(dayOffset)).plus(Duration.ofHours(hour));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
