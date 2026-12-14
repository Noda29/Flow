package app.flow.learning.api;

import app.flow.learning.api.PaymentDtos.MyPaymentsResponse;
import app.flow.learning.api.PaymentDtos.PayRequest;
import app.flow.learning.api.PaymentDtos.PayResponse;
import app.flow.learning.application.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** "Оплата" tab: the current student's own ledger. Other roles get 403 (checked in the service, role from the DB). */
@RestController
@RequestMapping("/api/payments/my")
@Tag(name = "Payments", description = "Журнал начислений и оплат студента (имитация, без эквайринга)")
class PaymentController {

    private final PaymentService service;

    PaymentController(PaymentService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            operationId = "myPayments",
            summary = "Мой журнал оплат и баланс",
            description = "Баланс считается по всему журналу, записи постранично, новые сначала. Только STUDENT.")
    MyPaymentsResponse myPayments(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return MyPaymentsResponse.from(service.myJournal(userId(jwt), page, size));
    }

    @PostMapping("/pay")
    @Operation(
            operationId = "pay",
            summary = "Оплатить (частично или полностью)",
            description = "Сумма больше нуля и не больше текущего долга, иначе 400. Одна транзакция: "
                    + "запись PAYMENT в журнал и новый баланс. Только STUDENT.")
    PayResponse pay(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PayRequest request) {
        return PayResponse.from(service.pay(userId(jwt), request.amount()));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
