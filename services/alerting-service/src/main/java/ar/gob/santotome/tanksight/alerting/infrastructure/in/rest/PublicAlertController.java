package ar.gob.santotome.tanksight.alerting.infrastructure.in.rest;

import ar.gob.santotome.tanksight.alerting.application.port.AlertingUseCase;
import ar.gob.santotome.tanksight.alerting.application.query.AlertViews.PagedView;
import ar.gob.santotome.tanksight.alerting.application.query.AlertViews.PublicAlertView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/alerts")
public class PublicAlertController {

  private final AlertingUseCase alertingUseCase;

  public PublicAlertController(AlertingUseCase alertingUseCase) {
    this.alertingUseCase = alertingUseCase;
  }

  @GetMapping
  public PagedView<PublicAlertView> listPublicAlerts(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(defaultValue = "true") boolean activeOnly) {
    return alertingUseCase.listPublicAlerts(page, size, activeOnly);
  }
}
