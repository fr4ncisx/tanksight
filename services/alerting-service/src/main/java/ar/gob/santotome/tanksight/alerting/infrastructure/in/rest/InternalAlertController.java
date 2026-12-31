package ar.gob.santotome.tanksight.alerting.infrastructure.in.rest;

import ar.gob.santotome.tanksight.alerting.application.port.AlertingUseCase;
import ar.gob.santotome.tanksight.alerting.domain.model.Alert;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/alerts")
public class InternalAlertController {

  private final AlertingUseCase alertingUseCase;

  public InternalAlertController(AlertingUseCase alertingUseCase) {
    this.alertingUseCase = alertingUseCase;
  }

  @GetMapping("/active")
  public List<Alert> listActiveAlerts() {
    return alertingUseCase.listAllActiveAlerts();
  }
}
