package ar.gob.santotome.tanksight.network.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateAlertRuleCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateScheduledCutCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateSupplySourceCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateTankCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateZoneCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateAlertRuleCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateScheduledCutCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateSupplySourceCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateTankCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateZoneCommand;
import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import ar.gob.santotome.tanksight.network.domain.model.AlertRule;
import ar.gob.santotome.tanksight.network.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.network.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.network.domain.model.DataConfidence;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCut;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCutStatus;
import ar.gob.santotome.tanksight.network.domain.model.SupplySource;
import ar.gob.santotome.tanksight.network.domain.model.SupplySourceType;
import ar.gob.santotome.tanksight.network.domain.model.Tank;
import ar.gob.santotome.tanksight.network.domain.model.TankGeometryType;
import ar.gob.santotome.tanksight.network.domain.model.Zone;
import ar.gob.santotome.tanksight.network.domain.port.AlertRuleRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.OutboxRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.ScheduledCutRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.SupplySourceRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.TankRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.ZoneRepositoryPort;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class NetworkCatalogApplicationServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");
  private final SupplySourceRepositoryPort sourceRepo = mock(SupplySourceRepositoryPort.class);
  private final TankRepositoryPort tankRepo = mock(TankRepositoryPort.class);
  private final ZoneRepositoryPort zoneRepo = mock(ZoneRepositoryPort.class);
  private final AlertRuleRepositoryPort ruleRepo = mock(AlertRuleRepositoryPort.class);
  private final ScheduledCutRepositoryPort cutRepo = mock(ScheduledCutRepositoryPort.class);
  private final OutboxRepositoryPort outbox = mock(OutboxRepositoryPort.class);
  private final NetworkCatalogApplicationService service =
      new NetworkCatalogApplicationService(
          new SupplySourceCatalogService(sourceRepo, outbox, Clock.fixed(NOW, ZoneOffset.UTC), 20),
          new TankCatalogService(
              sourceRepo, tankRepo, outbox, Clock.fixed(NOW, ZoneOffset.UTC), 20),
          new ZoneCatalogService(tankRepo, zoneRepo, outbox, Clock.fixed(NOW, ZoneOffset.UTC), 20),
          new AlertRuleCatalogService(
              tankRepo, ruleRepo, outbox, Clock.fixed(NOW, ZoneOffset.UTC), 20),
          new ScheduledCutCatalogService(
              zoneRepo, cutRepo, outbox, Clock.fixed(NOW, ZoneOffset.UTC), 20));

  @Test
  void coversSupplySourceTankZoneAlertRuleAndScheduledCutCrudAndConflicts() {
    UUID srcId = UUID.randomUUID();
    UUID tankId = UUID.randomUUID();
    UUID zoneId = UUID.randomUUID();
    UUID ruleId = UUID.randomUUID();
    UUID cutId = UUID.randomUUID();

    SupplySource src =
        new SupplySource(srcId, "SRC-1", "Fuente 1", SupplySourceType.AQUEDUCT, 500.0, DataConfidence.ESTIMATED, true, NOW, NOW);
    Tank tank =
        new Tank(tankId, "T-1", "Tanque 1", TankGeometryType.CYLINDRICAL, 5.0, null, 4.0, 314.16, -31.6, -60.7, 100.0, 90.0, srcId, null, DataConfidence.ESTIMATED, true, NOW, NOW);
    Zone zone =
        new Zone(zoneId, "Z-1", "Zona 1", tankId, "{\"type\":\"Polygon\",\"coordinates\":[]}", true, NOW, NOW);
    AlertRule rule =
        new AlertRule(ruleId, AlertRuleType.LOW_ETA, null, 180.0, null, 2, AlertSeverity.WARNING, true, NOW, NOW);
    ScheduledCut cut =
        new ScheduledCut(cutId, zoneId, "Z-1", "Zona 1", NOW.minusSeconds(60), NOW.plusSeconds(60), "Obra", ScheduledCutStatus.ACTIVE, NOW, NOW);

    when(sourceRepo.findByCode("SRC-1")).thenReturn(Optional.empty());
    when(sourceRepo.save(any())).thenAnswer(i -> i.getArgument(0));
    when(sourceRepo.findById(srcId)).thenReturn(Optional.of(src));
    when(sourceRepo.update(any())).thenAnswer(i -> i.getArgument(0));
    assertThat(
            service
                .createSupplySource(new CreateSupplySourceCommand("src-1", " Fuente ", SupplySourceType.AQUEDUCT, 500.0, null, true, " "))
                .code())
        .isEqualTo("SRC-1");
    when(sourceRepo.findByCode("SRC-1")).thenReturn(Optional.of(src));
    assertThatThrownBy(
            () ->
                service.createSupplySource(
                    new CreateSupplySourceCommand("src-1", "F", SupplySourceType.AQUEDUCT, 100.0, null, true, "c")))
        .isInstanceOf(NetworkDomainException.class);
    assertThat(
            service
                .updateSupplySource(new UpdateSupplySourceCommand(srcId, "Fuente 2", SupplySourceType.WELL_FIELD, 200.0, DataConfidence.VERIFIED, false, "c"))
                .nominalInflowM3h())
        .isEqualTo(200.0);
    assertThatThrownBy(
            () ->
                service.updateSupplySource(
                    new UpdateSupplySourceCommand(UUID.randomUUID(), null, null, null, null, null, null)))
        .isInstanceOf(NetworkDomainException.class);

    when(tankRepo.findByCode("T-1")).thenReturn(Optional.empty());
    when(tankRepo.save(any())).thenAnswer(i -> i.getArgument(0));
    when(tankRepo.findById(tankId)).thenReturn(Optional.of(tank));
    when(tankRepo.update(any())).thenAnswer(i -> i.getArgument(0));
    assertThat(
            service
                .createTank(
                    new CreateTankCommand("t-1", "Tanque", TankGeometryType.CYLINDRICAL, 5.0, null, 4.0, -31.6, -60.7, 100.0, 90.0, srcId, null, null, true, "c"))
                .maxCapacityM3())
        .isEqualTo(314.16);
    assertThat(
            service
                .updateTank(
                    new UpdateTankCommand(tankId, "Tanque 2", TankGeometryType.PRISMATIC, null, 200.0, 5.0, -31.6, -60.7, 120.0, 100.0, srcId, null, true, DataConfidence.VERIFIED, true, "c"))
                .maxCapacityM3())
        .isEqualTo(1000.0);
    when(tankRepo.findByCode("T-1")).thenReturn(Optional.of(tank));
    assertThatThrownBy(
            () ->
                service.createTank(
                    new CreateTankCommand("t-1", "T", TankGeometryType.CYLINDRICAL, 5.0, null, 4.0, -31.6, -60.7, 10, 10, srcId, null, null, true, "c")))
        .isInstanceOf(NetworkDomainException.class);

    when(zoneRepo.findByCode("Z-1")).thenReturn(Optional.empty());
    when(zoneRepo.save(any())).thenAnswer(i -> i.getArgument(0));
    when(zoneRepo.findById(zoneId)).thenReturn(Optional.of(zone));
    when(zoneRepo.update(any())).thenAnswer(i -> i.getArgument(0));
    assertThat(
            service
                .createZone(
                    new CreateZoneCommand("z-1", "Zona", tankId, "{\"type\":\"Polygon\",\"coordinates\":[]}", true, "c"))
                .code())
        .isEqualTo("Z-1");
    assertThat(
            service
                .updateZone(
                    new UpdateZoneCommand(zoneId, "Zona 2", tankId, null, false, "c"))
                .active())
        .isFalse();
    when(zoneRepo.findByCode("Z-1")).thenReturn(Optional.of(zone));
    assertThatThrownBy(
            () ->
                service.createZone(
                    new CreateZoneCommand("z-1", "Z", tankId, "{\"type\":\"Polygon\",\"coordinates\":[]}", true, "c")))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> service.updateZone(new UpdateZoneCommand(UUID.randomUUID(), "Z", null, null, null, null)))
        .isInstanceOf(NetworkDomainException.class);

    when(ruleRepo.findByTypeAndTank(AlertRuleType.LOW_ETA, null)).thenReturn(Optional.empty());
    when(ruleRepo.save(any())).thenAnswer(i -> i.getArgument(0));
    when(ruleRepo.findById(ruleId)).thenReturn(Optional.of(rule));
    when(ruleRepo.update(any())).thenAnswer(i -> i.getArgument(0));
    assertThat(
            service
                .createAlertRule(new CreateAlertRuleCommand(AlertRuleType.LOW_ETA, null, 180.0, null, 2, null, true, "c"))
                .severity())
        .isEqualTo(AlertSeverity.WARNING);
    assertThat(
            service
                .updateAlertRule(new UpdateAlertRuleCommand(ruleId, 120.0, null, 3, AlertSeverity.CRITICAL, false, "c"))
                .enabled())
        .isFalse();
    when(ruleRepo.findByTypeAndTank(AlertRuleType.LOW_ETA, null)).thenReturn(Optional.of(rule));
    assertThatThrownBy(
            () -> service.createAlertRule(new CreateAlertRuleCommand(AlertRuleType.LOW_ETA, null, 180.0, null, 2, null, true, "c")))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> service.updateAlertRule(new UpdateAlertRuleCommand(UUID.randomUUID(), null, null, null, null, null, null)))
        .isInstanceOf(NetworkDomainException.class);

    when(cutRepo.save(any())).thenAnswer(i -> i.getArgument(0));
    when(cutRepo.findById(cutId)).thenReturn(Optional.of(cut));
    when(cutRepo.update(any())).thenAnswer(i -> i.getArgument(0));
    assertThat(
            service
                .createScheduledCut(
                    new CreateScheduledCutCommand(zoneId, NOW.minusSeconds(10), NOW.plusSeconds(60), "Mantenimiento", "c"))
                .status())
        .isEqualTo(ScheduledCutStatus.ACTIVE);
    assertThat(
            service
                .createScheduledCut(
                    new CreateScheduledCutCommand(zoneId, NOW.plusSeconds(60), NOW.plusSeconds(120), "Futuro", "c"))
                .status())
        .isEqualTo(ScheduledCutStatus.SCHEDULED);
    assertThat(
            service
                .updateScheduledCut(
                    new UpdateScheduledCutCommand(cutId, NOW.minusSeconds(20), NOW.plusSeconds(120), "Editado", ScheduledCutStatus.ACTIVE, "c"))
                .reason())
        .isEqualTo("Editado");
    service.cancelScheduledCut(cutId, "c");
    verify(cutRepo, org.mockito.Mockito.times(2)).update(any());
    assertThatThrownBy(() -> service.cancelScheduledCut(UUID.randomUUID(), "c"))
        .isInstanceOf(NetworkDomainException.class);

    when(sourceRepo.findPage(0, 20)).thenReturn(List.of(src));
    when(tankRepo.findPage(0, 20)).thenReturn(List.of(tank));
    when(zoneRepo.findPage(0, 20)).thenReturn(List.of(zone));
    when(ruleRepo.findPage(0, 20)).thenReturn(List.of(rule));
    when(cutRepo.findPage(0, 20, false, NOW)).thenReturn(List.of(cut));
    when(zoneRepo.findAllActive()).thenReturn(List.of(zone));
    when(ruleRepo.findAllEnabled()).thenReturn(List.of(rule));
    when(cutRepo.findAllActive(NOW)).thenReturn(List.of(cut));

    assertThat(service.listSupplySources(-1, 0).size()).isEqualTo(20);
    assertThat(service.listTanks(0, 100).size()).isEqualTo(20);
    assertThat(service.listZones(0, 100).size()).isEqualTo(20);
    assertThat(service.listAlertRules(0, 100).size()).isEqualTo(20);
    assertThat(service.listScheduledCuts(0, 100, false).size()).isEqualTo(20);
    assertThat(service.listAllActiveZones()).hasSize(1);
    assertThat(service.listAllEnabledAlertRules()).hasSize(1);
    assertThat(service.listAllActiveScheduledCuts()).hasSize(1);
  }

  @Test
  @SuppressWarnings("unchecked")
  void matchesNetworkOpenApiAndEventSchema() throws IOException {
    Map<String, Object> spec =
        new Yaml()
            .load(Files.readString(Path.of("../../contracts/openapi/network-service.v1.yaml")));
    Map<String, Object> paths = (Map<String, Object>) spec.get("paths");
    assertThat(paths)
        .containsKeys(
            "/api/v1/public/scheduled-cuts",
            "/api/v1/admin/tanks",
            "/api/v1/admin/zones",
            "/api/v1/admin/alert-rules",
            "/internal/v1/tanks");

    JsonNode schema =
        JsonMapper.builder()
            .build()
            .readTree(
                Files.readString(Path.of("../../contracts/events/network.changed.v1.schema.json")));
    assertThat(schema.get("properties").get("type").get("const").asText())
        .isEqualTo("network.changed.v1");
  }
}
