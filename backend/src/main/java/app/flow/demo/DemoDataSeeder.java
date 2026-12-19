package app.flow.demo;

import app.flow.calendar.application.CalendarService;
import app.flow.calendar.application.CreateEventCommand;
import app.flow.calendar.domain.EventScope;
import app.flow.feed.application.FeedService;
import app.flow.identity.application.CreateUserCommand;
import app.flow.identity.application.UserAdminService;
import app.flow.identity.domain.Role;
import app.flow.learning.application.AttendanceMarkCommand;
import app.flow.learning.application.AttendanceService;
import app.flow.learning.application.AttendanceViews.HeldLesson;
import app.flow.learning.application.CatalogAdminService;
import app.flow.learning.application.CourseAdminService;
import app.flow.learning.application.CourseMaterialService;
import app.flow.learning.application.CreateLessonCommand;
import app.flow.learning.application.CreateMaterialCommand;
import app.flow.learning.application.LessonAdminService;
import app.flow.learning.application.PaymentService;
import app.flow.learning.application.StudyGroupAdminService;
import app.flow.learning.domain.AttendanceStatus;
import app.flow.learning.domain.LessonType;
import app.flow.learning.domain.MaterialKind;
import app.flow.notes.application.NoteService;
import app.flow.tasks.application.CreateCourseTaskCommand;
import app.flow.tasks.application.CreatePersonalTaskCommand;
import app.flow.tasks.application.TaskService;
import app.flow.tasks.domain.Submission;
import app.flow.tasks.domain.TaskKind;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills the database with a small, realistic college: group {@value #GROUP_CODE} with a curator, three teachers,
 * eight students, six weeks of lessons (one before the current week, four after it), attendance of every lesson that
 * has already started, materials, payments, tasks in every state, notes, posts and events.
 *
 * <p>The students form two cohorts: four "regular" ones with mixed scores and open deadlines (the main student shows
 * the ML risk and unpaid tuition), and four honour students who finished every course task with the maximum score.
 *
 * <p>Works only through the public {@code application} services of the modules, so every invariant, trigger and
 * domain event fires exactly as for real users: risk scores and notifications appear on their own after the commit.
 *
 * <p>Idempotent: if the demo group already exists nothing happens. Everything runs in one transaction, so a failure
 * leaves no half-seeded database behind.
 */
@Component
@Profile("demo")
public class DemoDataSeeder {

    public static final String GROUP_CODE = "D-23-2";

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private static final BigDecimal MAX_SCORE = new BigDecimal("100");
    private static final BigDecimal WEIGHT = BigDecimal.ONE;
    private static final LocalTime FIRST_PAIR = LocalTime.of(9, 0);
    private static final LocalTime SECOND_PAIR = LocalTime.of(10, 40);
    private static final Duration PAIR_LENGTH = Duration.ofMinutes(90);
    /** Weeks of timetable before the current week. */
    static final int WEEKS_BEFORE = 1;
    /** Weeks of timetable after the current week. */
    static final int WEEKS_AFTER = 4;
    /** Lessons in one seeded week: two pairs a day, Monday to Friday. */
    static final int LESSONS_PER_WEEK = 10;

    private final UserAdminService users;
    private final StudyGroupAdminService groups;
    private final CatalogAdminService catalog;
    private final CourseAdminService courses;
    private final LessonAdminService lessons;
    private final AttendanceService attendance;
    private final CourseMaterialService materials;
    private final PaymentService payments;
    private final TaskService tasks;
    private final NoteService notes;
    private final FeedService feed;
    private final CalendarService calendar;
    private final Clock clock;
    private final ZoneId zone;
    private final String password;

    @SuppressWarnings("java:S107") // one dependency per module it seeds
    public DemoDataSeeder(
            UserAdminService users,
            StudyGroupAdminService groups,
            CatalogAdminService catalog,
            CourseAdminService courses,
            LessonAdminService lessons,
            AttendanceService attendance,
            CourseMaterialService materials,
            PaymentService payments,
            TaskService tasks,
            NoteService notes,
            FeedService feed,
            CalendarService calendar,
            Clock clock,
            ZoneId zone,
            @Value("${flow.demo.password}") String password) {
        this.users = users;
        this.groups = groups;
        this.catalog = catalog;
        this.courses = courses;
        this.lessons = lessons;
        this.attendance = attendance;
        this.materials = materials;
        this.payments = payments;
        this.tasks = tasks;
        this.notes = notes;
        this.feed = feed;
        this.calendar = calendar;
        this.clock = clock;
        this.zone = zone;
        this.password = password;
    }

    /** @return {@code true} if the demo data was created, {@code false} if it was already there */
    @Transactional
    public boolean seed() {
        if (groups.existsByCode(GROUP_CODE)) {
            log.info("Demo data already present (group {}), skipping", GROUP_CODE);
            return false;
        }
        People people = seedPeople();
        Courses c = seedCourses(people);
        seedSchedule(c);
        seedAttendance(people, c);
        seedMaterials(people, c);
        seedPayments(people);
        seedTasks(people, c);
        seedCampus(people, c);
        log.info(
                "Demo data seeded: group {}, password of every @flow.edu user is set by flow.demo.password",
                GROUP_CODE);
        return true;
    }

    // --- people ---------------------------------------------------------------------------------------------------

    private People seedPeople() {
        Long groupId = groups.create(GROUP_CODE).id();
        Long curator = user("curator@flow.edu", "Нуриза Эльбакиева", Role.CURATOR, null, null);
        groups.assignCurator(groupId, curator);
        Long aidar = user("aidar@flow.edu", "Айдар Асакеев", Role.TEACHER, null, "Информационные технологии");
        Long ivanova = user("ivanova@flow.edu", "Елена Иванова", Role.TEACHER, null, "Иностранные языки");
        Long petrov = user("petrov@flow.edu", "Сергей Петров", Role.TEACHER, null, "Естественные науки");
        Long main = user("student@flow.edu", "Тимур Асанов", Role.STUDENT, groupId, null);
        Long s2 = user("student2@flow.edu", "Айпери Токтогулова", Role.STUDENT, groupId, null);
        Long s3 = user("student3@flow.edu", "Нурлан Жумабеков", Role.STUDENT, groupId, null);
        Long s4 = user("student4@flow.edu", "Мария Ким", Role.STUDENT, groupId, null);
        List<Long> honours = List.of(
                user("eldar@flow.edu", "Карыпбеков Эльдар", Role.STUDENT, groupId, null),
                user("begaim@flow.edu", "Абдуллаева Бегаим", Role.STUDENT, groupId, null),
                user("daudbek@flow.edu", "Умурзаков Даудбек", Role.STUDENT, groupId, null),
                user("azamat@flow.edu", "Данияров Азамат", Role.STUDENT, groupId, null));
        return new People(groupId, curator, aidar, ivanova, petrov, List.of(main, s2, s3, s4), honours);
    }

    private Long user(String email, String fullName, Role role, Long groupId, String department) {
        return users.create(new CreateUserCommand(email, password, fullName, role, groupId, department))
                .id();
    }

    // --- catalog, courses and this week's schedule ----------------------------------------------------------------

    private Courses seedCourses(People p) {
        Long db = catalog.createSubject("Базы данных").id();
        Long oop = catalog.createSubject("Объектно-ориентированное программирование")
                .id();
        Long math = catalog.createSubject("Математический анализ").id();
        Long english = catalog.createSubject("Английский язык").id();
        Long room101 = catalog.createRoom("101", 30).id();
        Long room204 = catalog.createRoom("204", 25).id();
        Long lab = catalog.createRoom("LAB-3", 16).id();
        return new Courses(
                courses.create(p.groupId(), db, p.aidar()).id(),
                courses.create(p.groupId(), oop, p.aidar()).id(),
                courses.create(p.groupId(), math, p.petrov()).id(),
                courses.create(p.groupId(), english, p.ivanova()).id(),
                room101,
                room204,
                lab);
    }

    /**
     * The same weekly timetable from {@value #WEEKS_BEFORE} week before the current one to {@value #WEEKS_AFTER} weeks
     * after it (college time zone), so the schedule is not empty a few days after seeding. The weeks never overlap,
     * so the EXCLUDE constraints on room, group and teacher hold.
     */
    private void seedSchedule(Courses c) {
        LocalDate thisMonday =
                LocalDate.now(clock.withZone(zone)).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        for (int week = -WEEKS_BEFORE; week <= WEEKS_AFTER; week++) {
            seedWeek(c, thisMonday.plusWeeks(week), week == 0);
        }
    }

    /** Two pairs a day, Monday to Friday. The Friday OOP pair is the midterm exam only in the current week. */
    private void seedWeek(Courses c, LocalDate monday, boolean examWeek) {
        lesson(c.db(), c.room101(), LessonType.LECTURE, monday, FIRST_PAIR, "Реляционная модель и ключи");
        lesson(c.oop(), c.lab(), LessonType.PRACTICE, monday, SECOND_PAIR, "Инкапсуляция и конструкторы");
        lesson(c.math(), c.room204(), LessonType.LECTURE, monday.plusDays(1), FIRST_PAIR, "Пределы функций");
        lesson(c.english(), c.room204(), LessonType.PRACTICE, monday.plusDays(1), SECOND_PAIR, "Job interview");
        lesson(c.db(), c.lab(), LessonType.LAB_WORK, monday.plusDays(2), FIRST_PAIR, "Нормализация до 3НФ");
        lesson(c.oop(), c.room101(), LessonType.LECTURE, monday.plusDays(2), SECOND_PAIR, "Наследование");
        lesson(c.math(), c.room204(), LessonType.PRACTICE, monday.plusDays(3), FIRST_PAIR, "Производные");
        lesson(c.english(), c.room204(), LessonType.PRACTICE, monday.plusDays(3), SECOND_PAIR, "Academic writing");
        lesson(c.db(), c.lab(), LessonType.PRACTICE, monday.plusDays(4), FIRST_PAIR, "Оконные функции SQL");
        if (examWeek) {
            lesson(c.oop(), c.room101(), LessonType.EXAM, monday.plusDays(4), SECOND_PAIR, "Промежуточный экзамен");
        } else {
            lesson(c.oop(), c.room101(), LessonType.PRACTICE, monday.plusDays(4), SECOND_PAIR, "Разбор задач по ООП");
        }
    }

    private void lesson(Long courseId, Long roomId, LessonType type, LocalDate day, LocalTime start, String topic) {
        Instant startsAt = day.atTime(start).atZone(zone).toInstant();
        lessons.create(new CreateLessonCommand(courseId, roomId, type, startsAt, startsAt.plus(PAIR_LENGTH), topic));
    }

    // --- attendance -----------------------------------------------------------------------------------------------

    private static final Map<AttendanceStatus, String> NOTES = Map.of(
            AttendanceStatus.LATE, "Опоздание на 15 минут",
            AttendanceStatus.EXCUSED, "Справка из поликлиники");

    /**
     * Marks every lesson that has already started. Most students are present; the main student has two absences, one
     * late arrival and one excused absence, so the "Посещаемость" tab shows living percentages right away.
     */
    private void seedAttendance(People p, Courses c) {
        Long main = p.main();
        Long s2 = p.students().get(1);
        Long s3 = p.students().get(2);
        Long s4 = p.students().get(3);
        AttendanceStatus present = AttendanceStatus.PRESENT;
        AttendanceStatus absent = AttendanceStatus.ABSENT;
        AttendanceStatus late = AttendanceStatus.LATE;
        markCourse(p, p.aidar(), c.db(), Map.of(main, List.of(present, absent), s3, List.of(present, present, late)));
        markCourse(p, p.aidar(), c.oop(), Map.of(main, List.of(late), s3, List.of(absent, absent)));
        markCourse(
                p, p.petrov(), c.math(), Map.of(main, List.of(present, AttendanceStatus.EXCUSED), s2, List.of(late)));
        markCourse(p, p.ivanova(), c.english(), Map.of(main, List.of(absent), s4, List.of(present, absent)));
    }

    /**
     * @param exceptions per student, the marks of the earliest lessons of the course (index 0 = the first lesson);
     *     every other mark is "present"
     */
    private void markCourse(People p, Long teacher, Long courseId, Map<Long, List<AttendanceStatus>> exceptions) {
        List<HeldLesson> held =
                new ArrayList<>(attendance.courseSheet(teacher, courseId).lessons());
        Collections.reverse(held); // the service lists the latest first
        List<Long> everyone =
                Stream.concat(p.students().stream(), p.honours().stream()).toList();
        for (int i = 0; i < held.size(); i++) {
            int index = i;
            List<AttendanceMarkCommand> marks = everyone.stream()
                    .map(student -> {
                        List<AttendanceStatus> own = exceptions.getOrDefault(student, List.of());
                        AttendanceStatus status = index < own.size() ? own.get(index) : AttendanceStatus.PRESENT;
                        return new AttendanceMarkCommand(student, status, NOTES.get(status));
                    })
                    .toList();
            attendance.mark(teacher, held.get(i).lessonId(), marks);
        }
    }

    // --- materials and payments -----------------------------------------------------------------------------------

    private void seedMaterials(People p, Courses c) {
        material(
                p.aidar(),
                c.db(),
                "Документация PostgreSQL 16",
                MaterialKind.LINK,
                "https://www.postgresql.org/docs/16/index.html");
        material(
                p.aidar(),
                c.db(),
                "Лекция 1. Реляционная модель (PDF)",
                MaterialKind.FILE,
                "https://example.com/flow-demo/db-lecture-1.pdf");
        material(
                p.aidar(),
                c.db(),
                "Шпаргалка по нормальным формам",
                MaterialKind.FILE,
                "https://example.com/flow-demo/normal-forms.pdf");
        material(p.aidar(), c.oop(), "Учебник Java (dev.java)", MaterialKind.LINK, "https://dev.java/learn/");
        material(
                p.aidar(),
                c.oop(),
                "Каталог паттернов проектирования",
                MaterialKind.LINK,
                "https://refactoring.guru/ru/design-patterns/catalog");
        material(
                p.petrov(),
                c.math(),
                "Задачник по пределам и производным",
                MaterialKind.FILE,
                "https://example.com/flow-demo/calculus-problems.pdf");
        material(
                p.petrov(),
                c.math(),
                "Видеокурс по матанализу",
                MaterialKind.LINK,
                "https://example.com/flow-demo/calculus-course");
        material(
                p.ivanova(),
                c.english(),
                "Cambridge Dictionary",
                MaterialKind.LINK,
                "https://dictionary.cambridge.org/");
        material(
                p.ivanova(),
                c.english(),
                "Essay writing guide",
                MaterialKind.FILE,
                "https://example.com/flow-demo/essay-guide.pdf");
    }

    private void material(Long teacherId, Long courseId, String title, MaterialKind kind, String url) {
        materials.create(teacherId, courseId, new CreateMaterialCommand(title, kind, url, null));
    }

    private void seedPayments(People p) {
        for (Long student : p.students()) {
            payments.charge(student, new BigDecimal("45000.00"), "Обучение, 2-й семестр");
            payments.charge(student, new BigDecimal("5000.00"), "Общежитие, декабрь");
        }
        // Partial payment: the main student still owes 30 000 KGS.
        payments.pay(p.main(), new BigDecimal("20000.00"));
    }

    // --- tasks ----------------------------------------------------------------------------------------------------

    /**
     * Tasks in every state, so progress charts and risk scores have something to show. Deadlines cannot lie in the
     * past (a task's deadline must follow its creation), so "burning" tasks are due within hours instead.
     *
     * <p>Every course task is assigned to the whole group; the honour students then finish all of them with the
     * maximum score, so each of their subjects shows 100 points and 100 % progress.
     */
    private void seedTasks(People p, Courses c) {
        List<CourseTask> created = new ArrayList<>();

        // Done and graded: scores of [main, student2, student3, student4].
        doneForAll(p, created, p.aidar(), TaskKind.TEACHER, c.db(), "ER-диаграмма учебной БД", days(3), 92, 78, 85, 64);
        doneForAll(p, created, p.aidar(), TaskKind.TEACHER, c.oop(), "UML-диаграмма классов", days(4), 88, 95, 70, 81);
        doneForAll(p, created, p.petrov(), TaskKind.TEACHER, c.math(), "Контрольная: пределы", days(5), 74, 90, 66, 58);
        doneForAll(
                p,
                created,
                p.ivanova(),
                TaskKind.TEACHER,
                c.english(),
                "Essay: My future profession",
                days(6),
                96,
                83,
                77,
                89);
        doneForAll(
                p,
                created,
                p.aidar(),
                TaskKind.GROUP,
                c.db(),
                "Групповой проект: схема в 3НФ",
                days(8),
                90,
                90,
                90,
                90);

        // Calm: plenty of time left (expected LOW risk).
        Long lab = courseTask(
                created, p.aidar(), TaskKind.TEACHER, c.oop(), "Лабораторная: наследование и полиморфизм", days(10));
        p.students().forEach(s -> tasks.advance(s, lab));
        Long derivatives = courseTask(created, p.petrov(), TaskKind.TEACHER, c.math(), "ДЗ: производные", days(12));
        tasks.advance(p.main(), derivatives);
        Long sql =
                courseTask(created, p.aidar(), TaskKind.TEACHER, c.db(), "SQL-запросы с оконными функциями", days(7));
        // Waits for the teacher's review; the main student hands in a link, so the demo shows what the teacher opens.
        submit(
                p.main(),
                sql,
                new Submission(
                        "https://github.com/flow-demo/sql-window-functions",
                        "Сделал все 5 запросов, в последнем не уверен в оконной рамке."));
        submit(p.students().get(1), sql);

        // Burning: due within hours, not started (expected MEDIUM/HIGH risk).
        courseTask(created, p.aidar(), TaskKind.TEACHER, c.db(), "Триггер истории статусов", hours(6));
        courseTask(created, p.aidar(), TaskKind.TEACHER, c.oop(), "Паттерн State: юнит-тесты", hours(14));
        courseTask(created, p.petrov(), TaskKind.TEACHER, c.math(), "Тест по интегралам", hours(20));
        Long miniProject =
                courseTask(created, p.aidar(), TaskKind.GROUP, c.oop(), "Групповой мини-проект Flow", hours(30));
        tasks.advance(p.main(), miniProject);

        // The main student's own tasks.
        Long normalForms = personal(p.main(), c.db(), "Повторить нормальные формы", days(2));
        tasks.advance(p.main(), normalForms);
        tasks.advance(p.main(), normalForms); // personal: IN_PROGRESS -> DONE
        Long examQuestions = personal(p.main(), c.oop(), "Подготовить вопросы к экзамену по ООП", days(5));
        tasks.advance(p.main(), examQuestions);
        personal(p.main(), null, "Дочитать главу про транзакции", hours(4));

        // Honour students: every course task of every subject done and graded with the maximum score.
        for (Long student : p.honours()) {
            for (CourseTask task : created) {
                gradeDone(task, student, MAX_SCORE);
            }
        }
    }

    private void doneForAll(
            People p,
            List<CourseTask> created,
            Long teacher,
            TaskKind kind,
            Long course,
            String title,
            Instant deadline,
            int... scores) {
        Long taskId = courseTask(created, teacher, kind, course, title, deadline);
        for (int i = 0; i < p.students().size(); i++) {
            gradeDone(new CourseTask(taskId, teacher), p.students().get(i), BigDecimal.valueOf(scores[i]));
        }
    }

    /** TODO -> IN_PROGRESS -> SUBMITTED -> DONE (the only path the V5 trigger allows), then the score. */
    private void gradeDone(CourseTask task, Long student, BigDecimal score) {
        submit(student, task.id());
        tasks.accept(task.teacher(), task.id(), student);
        tasks.grade(task.teacher(), task.id(), student, score);
    }

    private void submit(Long student, Long taskId) {
        submit(student, taskId, Submission.NONE);
    }

    private void submit(Long student, Long taskId, Submission submission) {
        tasks.advance(student, taskId); // TODO -> IN_PROGRESS
        tasks.advance(student, taskId, submission); // IN_PROGRESS -> SUBMITTED
    }

    /** A task for the whole group of the course ({@code studentIds == null}), remembered in {@code created}. */
    private Long courseTask(
            List<CourseTask> created, Long teacher, TaskKind kind, Long course, String title, Instant deadline) {
        Long id = tasks.createCourseTask(
                teacher,
                kind,
                new CreateCourseTaskCommand(
                        title, "Демо-задача: " + title, course, null, deadline, null, MAX_SCORE, WEIGHT));
        created.add(new CourseTask(id, teacher));
        return id;
    }

    private Long personal(Long student, Long course, String title, Instant deadline) {
        return tasks.createPersonal(student, new CreatePersonalTaskCommand(title, null, course, deadline));
    }

    // --- campus life ----------------------------------------------------------------------------------------------

    private void seedCampus(People p, Courses c) {
        Long main = p.main();
        notes.create(
                main,
                "Ключи и связи",
                "PK уникален и не NULL, FK ссылается на PK другой таблицы.",
                c.db(),
                true,
                List.of("бд"));
        notes.create(
                main,
                "Принципы SOLID",
                "S — одна причина для изменения, O — расширяем, а не правим.",
                c.oop(),
                false,
                List.of("ооп"));
        notes.create(
                main,
                "Таблица производных",
                "(x^n)' = n·x^(n-1); (sin x)' = cos x; (e^x)' = e^x.",
                c.math(),
                false,
                List.of("математика"));
        notes.create(
                main,
                "План на неделю",
                "Сдать ER-диаграмму, подготовиться к экзамену по ООП, оплатить учёбу.",
                null,
                false,
                List.of());

        Long announcement = feed.publish(
                p.aidar(),
                "Напоминаю: в пятницу промежуточный экзамен по ООП. " + "Вопросы и материалы уже во вкладке курса.");
        Long meeting =
                feed.publish(p.curator(), "Группа D-23-2, в среду кураторский час. Обсудим практику и стипендии.");
        Long question = feed.publish(main, "Кто собирает команду на хакатон? Ищу бэкендера и дизайнера.");
        feed.like(main, announcement);
        feed.like(p.students().get(1), meeting);
        feed.like(p.students().get(2), question);
        feed.follow(main, p.aidar());
        feed.follow(p.students().get(1), main);

        LocalDate today = LocalDate.now(clock.withZone(zone));
        Instant meetingStart = today.plusDays(2).atTime(15, 0).atZone(zone).toInstant();
        calendar.create(
                p.curator(),
                new CreateEventCommand(
                        EventScope.GROUP,
                        "Кураторский час",
                        "Практика, стипендии и вопросы группы",
                        meetingStart,
                        meetingStart.plus(Duration.ofHours(1)),
                        p.groupId()));
        Instant hackathonStart = today.plusDays(9).atTime(10, 0).atZone(zone).toInstant();
        calendar.create(
                p.curator(),
                new CreateEventCommand(
                        EventScope.GROUP,
                        "Хакатон колледжа",
                        "Команды по 3–4 человека, тема объявляется на открытии",
                        hackathonStart,
                        hackathonStart.plus(Duration.ofHours(8)),
                        p.groupId()));
    }

    // --- helpers --------------------------------------------------------------------------------------------------

    private Instant days(int days) {
        return clock.instant().plus(Duration.ofDays(days));
    }

    private Instant hours(int hours) {
        return clock.instant().plus(Duration.ofHours(hours));
    }

    /**
     * {@code students} are the regular cohort (index 0 is the main demo student), {@code honours} the four students
     * with the maximum score in every subject.
     */
    private record People(
            Long groupId,
            Long curator,
            Long aidar,
            Long ivanova,
            Long petrov,
            List<Long> students,
            List<Long> honours) {

        Long main() {
            return students.get(0);
        }
    }

    private record CourseTask(Long id, Long teacher) {}

    private record Courses(Long db, Long oop, Long math, Long english, Long room101, Long room204, Long lab) {}
}
