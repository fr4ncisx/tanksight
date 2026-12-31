package ar.gob.santotome.tanksight.network.infrastructure.in.rest;

import ar.gob.santotome.tanksight.network.application.port.NetworkCatalogUseCase;
import ar.gob.santotome.tanksight.network.domain.model.AlertRule;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCut;
import ar.gob.santotome.tanksight.network.domain.model.Tank;
import ar.gob.santotome.tanksight.network.domain.model.Zone;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1")
public class InternalNetworkController {

  private final NetworkCatalogUseCase catalogUseCase;

  public InternalNetworkController(NetworkCatalogUseCase catalogUseCase) {
    this.catalogUseCase = catalogUseCase;
  }

  @GetMapping("/tanks")
  public List<Tank> listActiveTanks() {
    return catalogUseCase.listAllActiveTanks();
  }

  @GetMapping("/tanks/{tankId}")
  public Tank getTank(@PathVariable UUID tankId) {
    return catalogUseCase.getTank(tankId);
  }

  @GetMapping("/zones")
  public List<Zone> listActiveZones() {
    return catalogUseCase.listAllActiveZones();
  }

  @GetMapping("/alert-rules")
  public List<AlertRule> listEnabledAlertRules() {
    return catalogUseCase.listAllEnabledAlertRules();
  }

  @GetMapping("/scheduled-cuts/active")
  public List<ScheduledCut> listActiveScheduledCuts() {
    return catalogUseCase.listAllActiveScheduledCuts();
  }
}
