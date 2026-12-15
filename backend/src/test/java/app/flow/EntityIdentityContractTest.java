package app.flow;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.calendar.domain.CalendarEvent;
import app.flow.calendar.domain.EventScope;
import app.flow.community.domain.ChatFactory;
import app.flow.community.domain.ChatMessage;
import app.flow.feed.domain.Post;
import app.flow.identity.domain.Student;
import app.flow.learning.domain.CourseMaterial;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.Lecture;
import app.flow.learning.domain.MaterialKind;
import app.flow.learning.domain.PaymentEntry;
import app.flow.learning.domain.Room;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.Subject;
import app.flow.notes.domain.Note;
import app.flow.notification.domain.Notification;
import app.flow.notification.domain.NotificationType;
import app.flow.tasks.domain.PersonalTask;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Identity contract shared by every JPA entity with a generated id: an unsaved entity equals only itself, saved
 * entities are equal exactly when they are the same database row (same id), and {@code hashCode} does not change when
 * the id is assigned on save, so an entity put into a {@link HashSet} before saving can still be found afterwards.
 *
 * <p>The id is set by reflection, the same way Hibernate fills the field when it loads or saves the row.
 */
class EntityIdentityContractTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final long TEACHER = 3L;

    static Stream<Arguments> entities() {
        return Stream.of(
                entity("Student", () -> new Student("s@flow.edu", "hash", "Студент", 1L, NOW)),
                entity("Subject", () -> new Subject("Базы данных", NOW)),
                entity("StudyGroup", () -> new StudyGroup("D-23-2", NOW)),
                entity("Room", () -> new Room("101", 30, NOW)),
                entity("CourseOffering", EntityIdentityContractTest::course),
                entity(
                        "Lecture",
                        () -> new Lecture(
                                course(), new Room("101", 30, NOW), NOW, NOW.plus(Duration.ofMinutes(90)), null, NOW)),
                entity(
                        "CourseMaterial",
                        () -> new CourseMaterial(
                                course(), null, TEACHER, "Лекция 1", MaterialKind.LINK, "https://example.com/1", NOW)),
                entity("PaymentEntry", () -> PaymentEntry.payment(1L, new BigDecimal("100.00"), NOW)),
                entity(
                        "PersonalTask",
                        () -> new PersonalTask("Повторить SQL", null, 1L, null, NOW.plus(Duration.ofDays(1)), NOW)),
                entity(
                        "TaskAssignment",
                        () -> new PersonalTask("Повторить SQL", null, 1L, null, null, NOW)
                                .getAssignments()
                                .getFirst()),
                entity("Note", () -> new Note(1L, "Ключи", "PK и FK", null, false, List.of(), NOW)),
                entity(
                        "Notification",
                        () -> new Notification(1L, NotificationType.NEW_TASK, "Новая задача", null, null, NOW)),
                entity("Post", () -> new Post(1L, "Привет, группа", NOW)),
                entity("Chat", () -> new ChatFactory().directChat(1L, 2L, NOW)),
                entity("ChatMessage", () -> new ChatMessage(1L, 2L, "Привет", NOW)),
                entity(
                        "CalendarEvent",
                        () -> new CalendarEvent(
                                EventScope.PERSONAL,
                                "Встреча",
                                null,
                                NOW,
                                NOW.plus(Duration.ofHours(1)),
                                1L,
                                null,
                                NOW)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("entities")
    void should_equalOnlyItself_when_notSaved(String name, Supplier<Object> fresh) {
        Object entity = fresh.get();
        Object twin = fresh.get();

        // Explicit equals() calls: assertThat(a).isEqualTo(a) would short-circuit on reference equality.
        assertThat(entity.equals(entity)).isTrue();
        assertThat(entity.equals(twin))
                .as("two unsaved entities with equal fields")
                .isFalse();
        assertThat(entity.equals(null)).isFalse();
        assertThat(entity.equals("not an entity")).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("entities")
    void should_beEqual_when_sameDatabaseId(String name, Supplier<Object> fresh) {
        Object loaded = withId(fresh.get(), 7L);
        Object loadedAgain = withId(fresh.get(), 7L);

        assertThat(loaded.equals(loadedAgain)).isTrue();
        assertThat(loadedAgain.equals(loaded)).isTrue();
        assertThat(loaded.hashCode()).isEqualTo(loadedAgain.hashCode());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("entities")
    void should_notBeEqual_when_differentRowsOrOneUnsaved(String name, Supplier<Object> fresh) {
        Object first = withId(fresh.get(), 7L);
        Object second = withId(fresh.get(), 8L);
        Object unsaved = fresh.get();

        assertThat(first.equals(second)).isFalse();
        assertThat(first.equals(unsaved)).isFalse();
        assertThat(unsaved.equals(first)).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("entities")
    void should_stayInHashSet_when_idAssignedOnSave(String name, Supplier<Object> fresh) {
        Object entity = fresh.get();
        Set<Object> set = new HashSet<>(List.of(entity));
        int before = entity.hashCode();

        withId(entity, 7L);

        assertThat(entity.hashCode()).isEqualTo(before);
        assertThat(set.contains(entity)).isTrue();
    }

    private static Arguments entity(String name, Supplier<Object> fresh) {
        return Arguments.of(name, fresh);
    }

    private static CourseOffering course() {
        return new CourseOffering(new StudyGroup("D-23-2", NOW), new Subject("Базы данных", NOW), TEACHER, NOW);
    }

    /** Also works for subtypes (e.g. {@code Lecture}), whose {@code id} is declared in the abstract base class. */
    private static Object withId(Object entity, long id) {
        for (Class<?> type = entity.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("id");
                field.setAccessible(true);
                field.set(entity, id);
                return entity;
            } catch (NoSuchFieldException e) {
                // declared higher up the hierarchy
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot set id on " + entity.getClass(), e);
            }
        }
        throw new IllegalStateException("No id field in " + entity.getClass());
    }
}
