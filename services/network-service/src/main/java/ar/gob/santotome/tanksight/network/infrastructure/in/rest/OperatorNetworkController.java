package ar.gob.santotome.tanksight.network.infrastructure.in.rest;

import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateScheduledCutCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateScheduledCutCommand;
import ar.gob.santotome.tanksight.network.application.port.NetworkCatalogUseCase;
import ar.gob.santotome.tanksight.network.application.query.PagedView;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCut;
import ar.gob.santotome.tanksight.network.domain.model.SupplySource;
import ar.gob.santotome.tanksight.network.domain.model.Tank;
import ar.gob.santotome.tanksight.network.domain.model.Zone;
import ar.gob.santotome.tanksight.network.infrastructure.in.rest.NetworkDtos.CreateScheduledCutRequest;
import ar.gob.santotome.tanksight.network.infrastructure.in.rest.NetworkDtos.UpdateScheduledCutRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operator")
public class OperatorNetworkController {

  private final NetworkCatalogUseCase catalogUseCase;

  public OperatorNetworkController(NetworkCatalogUseCase catalogUseCase) {
    this.catalogUseCase = catalogUseCase;
  }

  @GetMapping("/supply-sources")
  public PagedView<SupplySource> listSupplySources(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return catalogUseCase.listSupplySources(page, size);
  }

  @GetMapping("/tanks")
  public PagedView<Tank> listTanks(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return catalogUseCase.listTanks(page, size);
  }

  @GetMapping("/tanks/{tankId}")
  public Tank getTank(@PathVariable UUID tankId) {
    return catalogUseCase.getTank(tankId);
  }

  @GetMapping("/zones")
  public PagedView<Zone> listZones(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return catalogUseCase.listZones(page, size);
  }

  @GetMapping("/scheduled-cuts")
  public PagedView<ScheduledCut> listScheduledCuts(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size,
      @RequestParam(defaultValue = "false") boolean activeOnly) {
    return catalogUseCase.listScheduledCuts(page, size, activeOnly);
  }

  @PostMapping("/scheduled-cuts")
  @ResponseStatus(HttpStatus.CREATED)
  public ScheduledCut createScheduledCut(
      @Valid @RequestBody CreateScheduledCutRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return catalogUseCase.createScheduledCut(
        new CreateScheduledCutCommand(
            request.zoneId(),
            request.startsAt(),
            request.endsAt(),
            request.reason(),
            correlationId));
  }

  @PatchMapping("/scheduled-cuts/{cutId}")
  public ScheduledCut updateScheduledCut(
      @PathVariable UUID cutId,
      @Valid @RequestBody UpdateScheduledCutRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return catalogUseCase.updateScheduledCut(
        new UpdateScheduledCutCommand(
            cutId,
            request.startsAt(),
            request.endsAt(),
            request.reason(),
            request.status(),
            correlationId));
  }

  @DeleteMapping("/scheduled-cuts/{cutId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void cancelScheduledCut(
      @PathVariable UUID cutId,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    catalogUseCase.cancelScheduledCut(cutId, correlationId);
  }
}
