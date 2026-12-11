package app.flow.learning.api;

import app.flow.learning.api.LearningDtos.CreateRoomRequest;
import app.flow.learning.api.LearningDtos.CreateSubjectRequest;
import app.flow.learning.api.LearningDtos.RoomResponse;
import app.flow.learning.api.LearningDtos.SubjectResponse;
import app.flow.learning.api.LearningDtos.UpdateRoomRequest;
import app.flow.learning.api.LearningDtos.UpdateSubjectRequest;
import app.flow.learning.application.CatalogAdminService;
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
@RequestMapping("/api/admin")
@Tag(name = "Admin: catalog", description = "Предметы и аудитории (только ADMIN)")
class AdminCatalogController {

    private final CatalogAdminService service;

    AdminCatalogController(CatalogAdminService service) {
        this.service = service;
    }

    @GetMapping("/subjects")
    @Operation(summary = "Список предметов (по названию)")
    PageResponse<SubjectResponse> listSubjects(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(service.listSubjects(page, size), SubjectResponse::from);
    }

    @PostMapping("/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать предмет")
    SubjectResponse createSubject(@Valid @RequestBody CreateSubjectRequest request) {
        return SubjectResponse.from(service.createSubject(request.name()));
    }

    @PutMapping("/subjects/{subjectId}")
    @Operation(summary = "Переименовать предмет")
    SubjectResponse renameSubject(@PathVariable Long subjectId, @Valid @RequestBody UpdateSubjectRequest request) {
        return SubjectResponse.from(service.renameSubject(subjectId, request.name()));
    }

    @DeleteMapping("/subjects/{subjectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить предмет (409, если он изучается в курсах)")
    void deleteSubject(@PathVariable Long subjectId) {
        service.deleteSubject(subjectId);
    }

    @GetMapping("/rooms")
    @Operation(summary = "Список аудиторий (по коду)")
    PageResponse<RoomResponse> listRooms(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(service.listRooms(page, size), RoomResponse::from);
    }

    @PostMapping("/rooms")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать аудиторию")
    RoomResponse createRoom(@Valid @RequestBody CreateRoomRequest request) {
        return RoomResponse.from(service.createRoom(request.code(), request.capacity()));
    }

    @PutMapping("/rooms/{roomId}")
    @Operation(summary = "Изменить аудиторию (полная замена; без capacity вместимость неизвестна)")
    RoomResponse updateRoom(@PathVariable Long roomId, @Valid @RequestBody UpdateRoomRequest request) {
        return RoomResponse.from(service.updateRoom(roomId, request.code(), request.capacity()));
    }

    @DeleteMapping("/rooms/{roomId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить аудиторию (409, если в ней есть занятия)")
    void deleteRoom(@PathVariable Long roomId) {
        service.deleteRoom(roomId);
    }
}
