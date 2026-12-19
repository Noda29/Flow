package app.flow.tasks.application;

import app.flow.identity.application.UserView;
import app.flow.learning.application.CourseView;
import app.flow.tasks.domain.CourseGradebook;
import app.flow.tasks.domain.StudentGrade;
import app.flow.tasks.domain.TaskRepository;
import app.flow.tasks.domain.grading.CourseGradingPolicy;
import app.flow.tasks.domain.grading.CourseGradingPolicyRepository;
import app.flow.tasks.domain.grading.GpaScale;
import app.flow.tasks.domain.grading.GradingMethod;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Course grading: which strategy a course uses (set by its teacher) and the final results it produces. Only scored
 * works count; a student with none has no final result yet.
 */
@Service
public class GradingService {

    private final CourseGradingPolicyRepository policies;
    private final TaskRepository tasks;
    private final PeopleGateway people;
    private final LearningGateway learning;
    private final GpaScale gpaScale;

    public GradingService(
            CourseGradingPolicyRepository policies,
            TaskRepository tasks,
            PeopleGateway people,
            LearningGateway learning,
            GpaScale gpaScale) {
        this.policies = policies;
        this.tasks = tasks;
        this.people = people;
        this.learning = learning;
        this.gpaScale = gpaScale;
    }

    /** The course's teacher or one of its students may see how the course is graded. */
    @Transactional(readOnly = true)
    public GradingPolicyView policy(Long viewerId, Long courseId) {
        CourseView course = learning.course(courseId);
        if (!course.teacherId().equals(viewerId)) {
            learning.requireStudiedBy(courseId, people.requireStudent(viewerId));
        }
        return GradingPolicyView.of(policyOf(courseId));
    }

    @Transactional
    public GradingPolicyView changePolicy(Long teacherId, Long courseId, GradingMethod method, Integer bestN) {
        learning.requireTaughtBy(courseId, teacherId);
        CourseGradingPolicy policy = policyOf(courseId);
        policy.change(method, bestN);
        return GradingPolicyView.of(policies.save(policy));
    }

    /** Final results of every student of the course's group, read-only for the course's teacher or the group's curator. */
    @Transactional(readOnly = true)
    public List<StudentGradeView> courseGrades(Long viewerId, Long courseId) {
        CourseView course = learning.requireTaughtOrCuratedBy(courseId, viewerId);
        return grades(courseId, people.studentIdsOfGroup(course.groupId()));
    }

    /** The student's own final result in a course of their group. */
    @Transactional(readOnly = true)
    public StudentGradeView myGrade(Long studentId, Long courseId) {
        UserView student = people.requireStudent(studentId);
        learning.requireStudiedBy(courseId, student);
        return grades(courseId, List.of(studentId)).getFirst();
    }

    /**
     * The student's GPA over the courses of their group: each course's final result (by that course's own grading
     * strategy) turned into points by the college's {@link GpaScale}; courses without a result do not count.
     */
    @Transactional(readOnly = true)
    public GpaView myGpa(Long studentId) {
        UserView student = people.requireStudent(studentId);
        List<GpaView.CourseGpaView> courses = learning.coursesOfGroup(student.groupId()).stream()
                .sorted(Comparator.comparing(CourseView::subjectName))
                .map(course -> {
                    BigDecimal percent =
                            grades(course.id(), List.of(studentId)).getFirst().finalPercent();
                    return new GpaView.CourseGpaView(
                            course.id(),
                            course.subjectName(),
                            percent,
                            percent == null ? null : gpaScale.pointsFor(percent));
                })
                .toList();
        List<BigDecimal> graded = courses.stream()
                .map(GpaView.CourseGpaView::finalPercent)
                .filter(Objects::nonNull)
                .toList();
        return new GpaView(gpaScale.average(graded).orElse(null), gpaScale.maxPoints(), courses);
    }

    private List<StudentGradeView> grades(Long courseId, List<Long> studentIds) {
        CourseGradebook gradebook = new CourseGradebook(policyOf(courseId).strategy());
        List<StudentGrade> grades = gradebook.grades(tasks.findByCourseWithAssignments(courseId), studentIds);
        Map<Long, String> names = people.namesOf(studentIds);
        return grades.stream()
                .map(g -> new StudentGradeView(
                        new PersonView(g.studentId(), names.get(g.studentId())), g.gradedWorks(), g.finalPercent()))
                .toList();
    }

    private CourseGradingPolicy policyOf(Long courseId) {
        return policies.findById(courseId).orElseGet(() -> CourseGradingPolicy.defaultFor(courseId));
    }
}
