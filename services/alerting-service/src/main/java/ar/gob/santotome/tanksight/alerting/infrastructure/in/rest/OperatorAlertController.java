package ar.gob.santotome.tanksight.alerting.infrastructure.in.rest;

import ar.gob.santotome.tanksight.alerting.application.port.AlertingUseCase;
import ar.gob.santotome.tanksight.alerting.application.query.AlertViews.PagedView;
import ar.gob.santotome.tanksight.alerting.domain.model.Alert;
import ar.gob.santotome.tanksight.alerting.domain.model.AlertStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operator/alerts")
public class OperatorAlertController {

  private final AlertingUseCase alertingUseCase;

  public OperatorAlertController(AlertingUseCase alertingUseCase) {
    this.alertingUseCase = alertingUseCase;
  }

  @GetMapping
  public PagedView<Alert> listOperatorAlerts(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(required = false) AlertStatus status) {
    return alertingUseCase.listOperatorAlerts(page, size, status);
  }

  @PatchMapping("/{alertId}")
  public Alert updateAlert(
      @PathVariable UUID alertId,
      @Valid @RequestBody UpdateAlertRequest request,
      Authentication authentication,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return switch (request.action()) {
      case ACKNOWLEDGE -> alertingUseCase.acknowledge(alertId, authentication.getName(), correlationId);
      case RESOLVE -> alertingUseCase.resolve(alertId, authentication.getName(), correlationId);
    };
  }

  public enum AlertAction {
    ACKNOWLEDGE,
    RESOLVE
  }

  public record UpdateAlertRequest(@NotNull AlertAction action) {}
}
