package app.flow.learning.application;

import app.flow.identity.application.UserView;
import app.flow.learning.application.schedule.CourseAccessGuard;
import app.flow.learning.domain.CourseMaterial;
import app.flow.learning.domain.CourseMaterialRepository;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Materials of a course ("Материалы" tab). Order of checks in every method: unknown course → 404, no access → 403,
 * then the request itself (unknown material → 404, invalid data → 400).
 */
@Service
public class CourseMaterialService {

    private final CourseMaterialRepository materials;
    private final CourseOfferingRepository courses;
    private final LessonRepository lessons;
    private final CourseAccessGuard access;
    private final StaffDirectory staff;
    private final Clock clock;

    public CourseMaterialService(
            CourseMaterialRepository materials,
            CourseOfferingRepository courses,
            LessonRepository lessons,
            CourseAccessGuard access,
            StaffDirectory staff,
            Clock clock) {
        this.materials = materials;
        this.courses = courses;
        this.lessons = lessons;
        this.access = access;
        this.staff = staff;
        this.clock = clock;
    }

    /** Newest first; author names are loaded with one query for the whole list. */
    @Transactional(readOnly = true)
    public List<CourseMaterialView> list(Long viewerId, Long courseId) {
        CourseOffering course = requireCourse(courseId);
        // Role and group come from the database, not the token (same rule as the schedule).
        UserView viewer = staff.user(viewerId);
        access.requireReader(viewer, course);

        List<CourseMaterial> found = materials.findByCourseId(courseId);
        Set<Long> authorIds = found.stream().map(CourseMaterial::getAuthorId).collect(Collectors.toSet());
        Map<Long, String> names = authorIds.isEmpty() ? Map.of() : staff.namesOf(authorIds);
        return found.stream()
                .map(m -> CourseMaterialView.of(m, courseId, names.get(m.getAuthorId())))
                .toList();
    }

    @Transactional
    public CourseMaterialView create(Long viewerId, Long courseId, CreateMaterialCommand command) {
        CourseOffering course = requireCourse(courseId);
        access.requireTeacher(viewerId, course);

        Lesson lesson = command.lessonId() == null ? null : requireLesson(command.lessonId());
        CourseMaterial material = materials.save(new CourseMaterial(
                course, lesson, viewerId, command.title(), command.kind(), command.url(), clock.instant()));
        return CourseMaterialView.of(material, courseId, staff.user(viewerId).fullName());
    }

    @Transactional
    public void delete(Long viewerId, Long courseId, Long materialId) {
        CourseOffering course = requireCourse(courseId);
        access.requireTeacher(viewerId, course);

        CourseMaterial material = materials
                .findById(materialId)
                .filter(m -> m.belongsTo(courseId))
                .orElseThrow(() -> new NotFoundException("Материал " + materialId + " не найден в курсе " + courseId));
        materials.delete(material);
    }

    private CourseOffering requireCourse(Long courseId) {
        return courses.findById(courseId).orElseThrow(() -> new NotFoundException("Курс " + courseId + " не найден"));
    }

    // A wrong lessonId is a mistake in the request body, not a missing resource of the URL: 400, not 404.
    private Lesson requireLesson(Long lessonId) {
        return lessons.findById(lessonId)
                .orElseThrow(() -> new IllegalArgumentException("Занятие " + lessonId + " не найдено"));
    }
}
