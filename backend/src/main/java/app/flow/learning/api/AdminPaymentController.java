package app.flow.learning.api;

import app.flow.learning.api.PaymentDtos.CreateChargeRequest;
import app.flow.learning.api.PaymentDtos.PaymentEntryResponse;
import app.flow.learning.application.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/payments")
@Tag(name = "Admin: payments", description = "Начисления студентам (только ADMIN)")
class AdminPaymentController {

    private final PaymentService service;

    AdminPaymentController(PaymentService service) {
        this.service = service;
    }

    @PostMapping("/charges")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createPaymentCharge",
            summary = "Начислить студенту сумму к оплате (KGS)",
            description = "404, если пользователя нет; 400, если пользователь не студент.")
    PaymentEntryResponse createCharge(@Valid @RequestBody CreateChargeRequest request) {
        return PaymentEntryResponse.from(service.charge(request.studentId(), request.amount(), request.description()));
    }
}
