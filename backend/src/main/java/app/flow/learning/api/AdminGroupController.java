package app.flow.learning.api;

import app.flow.learning.api.LearningDtos.AssignCuratorRequest;
import app.flow.learning.api.LearningDtos.CreateGroupRequest;
import app.flow.learning.api.LearningDtos.GroupResponse;
import app.flow.learning.api.LearningDtos.RenameGroupRequest;
import app.flow.learning.application.StudyGroupAdminService;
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
@RequestMapping("/api/admin/groups")
@Tag(name = "Admin: groups", description = "Учебные группы и кураторы (только ADMIN)")
class AdminGroupController {

    private final StudyGroupAdminService service;

    AdminGroupController(StudyGroupAdminService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(operationId = "adminGroups", summary = "Список групп (по коду)")
    PageResponse<GroupResponse> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(service.list(page, size), GroupResponse::from);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createGroup", summary = "Создать группу")
    GroupResponse create(@Valid @RequestBody CreateGroupRequest request) {
        return GroupResponse.from(service.create(request.code()));
    }

    @PutMapping("/{groupId}")
    @Operation(summary = "Переименовать группу")
    GroupResponse rename(@PathVariable Long groupId, @Valid @RequestBody RenameGroupRequest request) {
        return GroupResponse.from(service.rename(groupId, request.code()));
    }

    @DeleteMapping("/{groupId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteGroup", summary = "Удалить пустую группу (409, если в ней есть студенты или курсы)")
    void delete(@PathVariable Long groupId) {
        service.delete(groupId);
    }

    @PutMapping("/{groupId}/curator")
    @Operation(summary = "Назначить куратора группы")
    GroupResponse assignCurator(@PathVariable Long groupId, @Valid @RequestBody AssignCuratorRequest request) {
        return GroupResponse.from(service.assignCurator(groupId, request.curatorId()));
    }

    @DeleteMapping("/{groupId}/curator")
    @Operation(summary = "Снять куратора группы")
    GroupResponse removeCurator(@PathVariable Long groupId) {
        return GroupResponse.from(service.removeCurator(groupId));
    }
}
