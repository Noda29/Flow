package app.flow.learning.api;

import app.flow.learning.api.LearningDtos.CourseResponse;
import app.flow.learning.api.LearningDtos.CreateCourseRequest;
import app.flow.learning.api.LearningDtos.ReassignTeacherRequest;
import app.flow.learning.application.CourseAdminService;
import app.flow.shared.api.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/courses")
@Tag(name = "Admin: courses", description = "Курсы групп (только ADMIN)")
class AdminCourseController {

    private final CourseAdminService service;

    AdminCourseController(CourseAdminService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(operationId = "adminCourses", summary = "Список курсов (по группе, затем предмету)")
    PageResponse<CourseResponse> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(service.list(page, size), CourseResponse::from);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createCourse", summary = "Создать курс: группа + предмет + преподаватель")
    CourseResponse create(@Valid @RequestBody CreateCourseRequest request) {
        return CourseResponse.from(service.create(request.groupId(), request.subjectId(), request.teacherId()));
    }

    @PutMapping("/{courseId}/teacher")
    @Operation(summary = "Передать курс другому преподавателю (вместе со всеми занятиями)")
    CourseResponse reassign(@PathVariable Long courseId, @Valid @RequestBody ReassignTeacherRequest request) {
        return CourseResponse.from(service.reassign(courseId, request.teacherId()));
    }

    @DeleteMapping("/{courseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteCourse", summary = "Удалить курс без занятий (409, если у курса есть занятия)")
    void delete(@PathVariable Long courseId) {
        service.delete(courseId);
    }
}
