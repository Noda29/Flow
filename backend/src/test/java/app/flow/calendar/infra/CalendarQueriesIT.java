package app.flow.calendar.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import app.flow.IntegrationTest;
import app.flow.calendar.domain.Audience;
import app.flow.calendar.domain.CalendarItem;
import app.flow.calendar.domain.CalendarQueries;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Who sees what in the calendar, on one set of known data. */
@IntegrationTest
@Transactional
class CalendarQueriesIT {

    private static final Instant FROM = Instant.parse("2026-05-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-06-01T00:00:00Z");

    private final CalendarQueries queries;
    private final JdbcClient jdbc;

    private long groupA;
    private long groupB;
    private long anna; // group A
    private long boris; // group A
    private long teacher; // teaches group A
    private long admin;

    @Autowired
    CalendarQueriesIT(CalendarQueries queries, JdbcClient jdbc) {
        this.queries = queries;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        groupA = id("insert into study_groups (code) values ('D-23-2') returning id");
        groupB = id("insert into study_groups (code) values ('D-23-1') returning id");
        anna = user("STUDENT", "anna@flow.kg", groupA, null);
        boris = user("STUDENT", "boris@flow.kg", groupA, null);
        teacher = user("TEACHER", "t@flow.kg", null, "ИТ");
        long otherTeacher = user("TEACHER", "t2@flow.kg", null, "ИТ");
        admin = user("ADMIN", "admin@flow.kg", null, null);
        long room = id("insert into rooms (code) values ('209') returning id");
        long subject = id("insert into subjects (name) values ('UX-UI') returning id");
        long courseA = course(groupA, subject, teacher);
        long courseB = course(groupB, subject, otherTeacher);
        lesson(courseA, groupA, teacher, room, "2026-05-20T04:00:00Z");
        lesson(courseB, groupB, otherTeacher, room, "2026-05-21T04:00:00Z");
        long task = id(("insert into tasks (kind, title, author_id, course_offering_id, deadline, weight) values "
                        + "('TEACHER', 'Эссе', %d, %d, '2026-05-25T12:00:00Z', 1) returning id")
                .formatted(teacher, courseA));
        assign(task, anna);
        assign(task, boris);
        event("PERSONAL", "Личное Анны", anna, null, "2026-05-10T10:00:00Z");
        event("GROUP", "Встреча с куратором", teacher, groupA, "2026-05-12T10:00:00Z");
        event("GROUP", "Чужая группа", otherTeacher, groupB, "2026-05-12T11:00:00Z");
        event("COLLEGE", "День открытых дверей", admin, null, "2026-05-15T10:00:00Z");
        jdbc.sql("update calendar_events set description = 'Актовый зал, 10:00' where title = 'День открытых дверей'")
                .update();
        event("COLLEGE", "Летом", admin, null, "2026-07-01T10:00:00Z"); // outside the period
    }

    @Test
    void should_showStudentOwnGroupDeadlinesAndEvents_when_studentViews() {
        Audience student = new Audience(anna, Set.of(groupA), Set.of(groupA), false, Set.of(), false);

        assertThat(titles(queries.itemsBetween(student, FROM, TO)))
                .containsExactly("Личное Анны", "Встреча с куратором", "День открытых дверей", "UX-UI", "Эссе");
    }

    @Test
    void should_showTeacherOwnLessonsAndEachDeadlineOnce_when_teacherViews() {
        Audience teaching = new Audience(teacher, Set.of(), Set.of(groupA), true, Set.of(groupA), false);

        List<CalendarItem> items = queries.itemsBetween(teaching, FROM, TO);

        // Two students are assigned to "Эссе", but the teacher sees the deadline once.
        assertThat(titles(items)).containsExactly("Встреча с куратором", "День открытых дверей", "UX-UI", "Эссе");
        assertThat(items).extracting(CalendarItem::itemType).contains("LESSON", "EVENT", "TASK_DEADLINE");
    }

    @Test
    void should_showOnlyCollegeAndOwnEvents_when_adminViews() {
        Audience administrator = new Audience(admin, Set.of(), Set.of(), false, Set.of(), true);

        assertThat(titles(queries.itemsBetween(administrator, FROM, TO))).containsExactly("День открытых дверей");
    }

    @Test
    void should_returnEventDescriptionAndNullForLessonsAndDeadlines_when_studentViews() {
        Audience student = new Audience(anna, Set.of(groupA), Set.of(groupA), false, Set.of(), false);

        List<CalendarItem> items = queries.itemsBetween(student, FROM, TO);

        assertThat(items)
                .filteredOn(i -> i.title().equals("День открытых дверей"))
                .extracting(CalendarItem::description)
                .containsExactly("Актовый зал, 10:00");
        assertThat(items)
                .filteredOn(i -> i.title().equals("Личное Анны"))
                .extracting(CalendarItem::description)
                .containsExactly((String) null);
        assertThat(items)
                .filteredOn(i -> !i.itemType().equals("EVENT"))
                .extracting(CalendarItem::description)
                .containsOnlyNulls();
    }

    @Test
    void should_returnRoomAndTopicOfLessonsOnly_when_itemsListed() {
        jdbc.sql("update lessons set topic = 'Типографика в UI' where group_id = :g")
                .param("g", groupA)
                .update();
        Audience student = new Audience(anna, Set.of(groupA), Set.of(groupA), false, Set.of(), false);

        List<CalendarItem> items = queries.itemsBetween(student, FROM, TO);

        assertThat(items)
                .filteredOn(i -> i.itemType().equals("LESSON"))
                .extracting(CalendarItem::location, CalendarItem::topic)
                .containsExactly(tuple("209", "Типографика в UI"));
        assertThat(items)
                .filteredOn(i -> !i.itemType().equals("LESSON"))
                .extracting(CalendarItem::location)
                .containsOnlyNulls();
    }

    @Test
    void should_returnNextItemsFromMoment_when_upcomingRequested() {
        Audience student = new Audience(anna, Set.of(groupA), Set.of(groupA), false, Set.of(), false);

        assertThat(titles(queries.upcoming(student, Instant.parse("2026-05-14T00:00:00Z"), 2)))
                .containsExactly("День открытых дверей", "UX-UI");
    }

    private static List<String> titles(List<CalendarItem> items) {
        return items.stream().map(CalendarItem::title).toList();
    }

    private long user(String role, String email, Long group, String department) {
        return jdbc.sql("insert into users (role, email, password_hash, full_name, group_id, department) "
                        + "values (:role, :email, 'x', 'Имя', :group, :dep) returning id")
                .param("role", role)
                .param("email", email)
                .param("group", group)
                .param("dep", department)
                .query(Long.class)
                .single();
    }

    private long course(long group, long subject, long teacherId) {
        return id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, subject, teacherId));
    }

    private void lesson(long course, long group, long teacherId, long room, String start) {
        id(("insert into lessons (lesson_type, course_offering_id, group_id, teacher_id, room_id, starts_at, ends_at) "
                        + "values ('LECTURE', %d, %d, %d, %d, '%s', timestamptz '%s' + interval '90 minutes') "
                        + "returning id")
                .formatted(course, group, teacherId, room, start, start));
    }

    private void assign(long task, long student) {
        id("insert into task_assignments (task_id, student_id) values (%d, %d) returning id".formatted(task, student));
    }

    private void event(String scope, String title, long owner, Long group, String start) {
        jdbc.sql("insert into calendar_events (scope, title, starts_at, ends_at, owner_id, group_id) "
                        + "values (:scope, :title, cast(:start as timestamptz), "
                        + "cast(:start as timestamptz) + interval '1 hour', :owner, :group)")
                .param("scope", scope)
                .param("title", title)
                .param("start", start)
                .param("owner", owner)
                .param("group", group)
                .update();
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
