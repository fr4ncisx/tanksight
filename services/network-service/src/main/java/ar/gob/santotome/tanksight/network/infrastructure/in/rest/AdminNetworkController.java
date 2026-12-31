package ar.gob.santotome.tanksight.network.infrastructure.in.rest;

import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateAlertRuleCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateSupplySourceCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateTankCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateZoneCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateAlertRuleCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateSupplySourceCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateTankCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateZoneCommand;
import ar.gob.santotome.tanksight.network.application.port.NetworkCatalogUseCase;
import ar.gob.santotome.tanksight.network.application.query.PagedView;
import ar.gob.santotome.tanksight.network.domain.model.AlertRule;
import ar.gob.santotome.tanksight.network.domain.model.SupplySource;
import ar.gob.santotome.tanksight.network.domain.model.Tank;
import ar.gob.santotome.tanksight.network.domain.model.Zone;
import ar.gob.santotome.tanksight.network.infrastructure.in.rest.NetworkDtos.CreateAlertRuleRequest;
import ar.gob.santotome.tanksight.network.infrastructure.in.rest.NetworkDtos.CreateSupplySourceRequest;
import ar.gob.santotome.tanksight.network.infrastructure.in.rest.NetworkDtos.CreateTankRequest;
import ar.gob.santotome.tanksight.network.infrastructure.in.rest.NetworkDtos.CreateZoneRequest;
import ar.gob.santotome.tanksight.network.infrastructure.in.rest.NetworkDtos.UpdateAlertRuleRequest;
import ar.gob.santotome.tanksight.network.infrastructure.in.rest.NetworkDtos.UpdateSupplySourceRequest;
import ar.gob.santotome.tanksight.network.infrastructure.in.rest.NetworkDtos.UpdateTankRequest;
import ar.gob.santotome.tanksight.network.infrastructure.in.rest.NetworkDtos.UpdateZoneRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/v1/admin")
public class AdminNetworkController {

  private final NetworkCatalogUseCase catalogUseCase;

  public AdminNetworkController(NetworkCatalogUseCase catalogUseCase) {
    this.catalogUseCase = catalogUseCase;
  }

  @GetMapping("/supply-sources")
  public PagedView<SupplySource> listSupplySources(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return catalogUseCase.listSupplySources(page, size);
  }

  @PostMapping("/supply-sources")
  @ResponseStatus(HttpStatus.CREATED)
  public SupplySource createSupplySource(
      @Valid @RequestBody CreateSupplySourceRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return catalogUseCase.createSupplySource(
        new CreateSupplySourceCommand(
            request.code(),
            request.name(),
            request.sourceType(),
            request.nominalInflowM3h(),
            request.dataConfidence(),
            request.active() == null || request.active(),
            correlationId));
  }

  @PatchMapping("/supply-sources/{sourceId}")
  public SupplySource updateSupplySource(
      @PathVariable UUID sourceId,
      @Valid @RequestBody UpdateSupplySourceRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return catalogUseCase.updateSupplySource(
        new UpdateSupplySourceCommand(
            sourceId,
            request.name(),
            request.sourceType(),
            request.nominalInflowM3h(),
            request.dataConfidence(),
            request.active(),
            correlationId));
  }

  @GetMapping("/tanks")
  public PagedView<Tank> listTanks(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return catalogUseCase.listTanks(page, size);
  }

  @PostMapping("/tanks")
  @ResponseStatus(HttpStatus.CREATED)
  public Tank createTank(
      @Valid @RequestBody CreateTankRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return catalogUseCase.createTank(
        new CreateTankCommand(
            request.code(),
            request.name(),
            request.geometryType(),
            request.radiusMeters(),
            request.baseAreaM2(),
            request.maxHeightMeters(),
            request.latitude(),
            request.longitude(),
            request.baselineInflowM3h(),
            request.baselineOutflowM3h(),
            request.supplySourceId(),
            request.upstreamTankId(),
            request.dataConfidence(),
            request.active() == null || request.active(),
            correlationId));
  }

  @PatchMapping("/tanks/{tankId}")
  public Tank updateTank(
      @PathVariable UUID tankId,
      @Valid @RequestBody UpdateTankRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return catalogUseCase.updateTank(
        new UpdateTankCommand(
            tankId,
            request.name(),
            request.geometryType(),
            request.radiusMeters(),
            request.baseAreaM2(),
            request.maxHeightMeters(),
            request.latitude(),
            request.longitude(),
            request.baselineInflowM3h(),
            request.baselineOutflowM3h(),
            request.supplySourceId(),
            request.upstreamTankId(),
            Boolean.TRUE.equals(request.clearUpstreamTank()),
            request.dataConfidence(),
            request.active(),
            correlationId));
  }

  @GetMapping("/zones")
  public PagedView<Zone> listZones(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return catalogUseCase.listZones(page, size);
  }

  @PostMapping("/zones")
  @ResponseStatus(HttpStatus.CREATED)
  public Zone createZone(
      @Valid @RequestBody CreateZoneRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return catalogUseCase.createZone(
        new CreateZoneCommand(
            request.code(),
            request.name(),
            request.tankId(),
            request.polygonGeoJson(),
            request.active() == null || request.active(),
            correlationId));
  }

  @PatchMapping("/zones/{zoneId}")
  public Zone updateZone(
      @PathVariable UUID zoneId,
      @Valid @RequestBody UpdateZoneRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return catalogUseCase.updateZone(
        new UpdateZoneCommand(
            zoneId,
            request.name(),
            request.tankId(),
            request.polygonGeoJson(),
            request.active(),
            correlationId));
  }

  @GetMapping("/alert-rules")
  public PagedView<AlertRule> listAlertRules(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return catalogUseCase.listAlertRules(page, size);
  }

  @PostMapping("/alert-rules")
  @ResponseStatus(HttpStatus.CREATED)
  public AlertRule createAlertRule(
      @Valid @RequestBody CreateAlertRuleRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return catalogUseCase.createAlertRule(
        new CreateAlertRuleCommand(
            request.ruleType(),
            request.tankId(),
            request.thresholdValue(),
            request.windowMinutes(),
            request.confirmationReadings(),
            request.severity(),
            request.enabled() == null || request.enabled(),
            correlationId));
  }

  @PatchMapping("/alert-rules/{ruleId}")
  public AlertRule updateAlertRule(
      @PathVariable UUID ruleId,
      @Valid @RequestBody UpdateAlertRuleRequest request,
      @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId) {
    return catalogUseCase.updateAlertRule(
        new UpdateAlertRuleCommand(
            ruleId,
            request.thresholdValue(),
            request.windowMinutes(),
            request.confirmationReadings(),
            request.severity(),
            request.enabled(),
            correlationId));
  }
}
