package ar.gob.santotome.tanksight.realtime.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.AlertSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.PublicOverviewView;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ScheduledCutSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.TankSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.RealtimeModels.ZoneSnapshot;
import ar.gob.santotome.tanksight.realtime.domain.model.ServiceCondition;
import ar.gob.santotome.tanksight.realtime.domain.model.ServiceStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ZoneStatusProjectorTest {

  private static final Instant NOW = Instant.parse("2026-12-25T15:00:00Z");

  @Test
  void prioritizesScheduledCutOverOutOfServiceOverAtRiskOverNormal() {
    UUID zCut = UUID.randomUUID();
    UUID zOut = UUID.randomUUID();
    UUID zRisk = UUID.randomUUID();
    UUID zNorm = UUID.randomUUID();
    UUID zCancelled = UUID.randomUUID();

    List<AlertSnapshot> alerts =
        List.of(
            alert(zCut, "OPEN", "OUT_OF_SERVICE"),
            alert(zOut, "ACKNOWLEDGED", "OUT_OF_SERVICE"),
            alert(zRisk, "OPEN", "AT_RISK"),
            alert(zNorm, "RESOLVED", "OUT_OF_SERVICE"));
    List<ScheduledCutSnapshot> cuts =
        List.of(
            new ScheduledCutSnapshot(
                UUID.randomUUID(),
                zCut,
                "Z-CUT",
                "Zona Corte",
                NOW.minusSeconds(60),
                NOW.plusSeconds(60),
                "Mantenimiento",
                "SCHEDULED"),
            new ScheduledCutSnapshot(
                UUID.randomUUID(),
                zCancelled,
                "Z-CAN",
                "Zona Cancelada",
                NOW.minusSeconds(60),
                NOW.plusSeconds(60),
                "Cancelado",
                "CANCELLED"));

    assertThat(ZoneStatusProjector.deriveZoneStatus(zCut, alerts, cuts, NOW))
        .isEqualTo(ServiceStatus.SCHEDULED_CUT);
    assertThat(ZoneStatusProjector.deriveZoneStatus(zOut, alerts, cuts, NOW))
        .isEqualTo(ServiceStatus.OUT_OF_SERVICE);
    assertThat(ZoneStatusProjector.deriveZoneStatus(zRisk, alerts, cuts, NOW))
        .isEqualTo(ServiceStatus.AT_RISK);
    assertThat(ZoneStatusProjector.deriveZoneStatus(zNorm, alerts, cuts, NOW))
        .isEqualTo(ServiceStatus.NORMAL);
    assertThat(ZoneStatusProjector.deriveZoneStatus(zCancelled, alerts, cuts, NOW))
        .isEqualTo(ServiceStatus.NORMAL);
  }

  @Test
  void projectsServiceConditionsWithoutExposingPublicFlowMetrics() {
    UUID tankId = UUID.randomUUID();
    UUID z1 = UUID.randomUUID();
    UUID z2 = UUID.randomUUID();
    UUID z3 = UUID.randomUUID();
    UUID z4 = UUID.randomUUID();
    List<ZoneSnapshot> zones =
        List.of(
            new ZoneSnapshot(z1, "Z-1", "Zona 1", tankId, "{}", ServiceStatus.NORMAL, 0, NOW),
            new ZoneSnapshot(z2, "Z-2", "Zona 2", tankId, "{}", ServiceStatus.NORMAL, 0, NOW),
            new ZoneSnapshot(z3, "Z-3", "Zona 3", tankId, "{}", ServiceStatus.NORMAL, 0, NOW),
            new ZoneSnapshot(z4, "Z-4", "Zona 4", tankId, "{}", ServiceStatus.NORMAL, 0, NOW));
    List<TankSnapshot> tanks =
        List.of(
            new TankSnapshot(
                tankId, "CIST-1", "Cisterna 1", -31.6, -60.7, 6.0, 1000.0, 180.0, 144.0, 50.0, 40.0,
                4.5, 75.0, 750.0, 120.0, 36.0, "ESTIMATED", NOW));
    List<AlertSnapshot> alerts =
        List.of(
            alert(z1, "OPEN", "AT_RISK", "LOW_LEVEL"),
            alert(z2, "RESOLVED", "OUT_OF_SERVICE", "LOW_LEVEL"),
            alert(z3, "OPEN", "AT_RISK", "LOW_INFLOW"),
            alert(z4, "OPEN", "AT_RISK", "VALVE_FAULT"));
    List<ScheduledCutSnapshot> cuts =
        List.of(
            new ScheduledCutSnapshot(
                UUID.randomUUID(),
                z2,
                "Z-2",
                "Zona 2",
                NOW.plusSeconds(3600),
                NOW.plusSeconds(7200),
                "Futuro",
                "SCHEDULED"));

    PublicOverviewView view =
        ZoneStatusProjector.buildPublicOverview(zones, tanks, alerts, cuts, NOW);

    assertThat(view.totalZones()).isEqualTo(4);
    assertThat(view.atRiskZones()).isEqualTo(3);
    assertThat(view.normalZones()).isEqualTo(1);
    assertThat(view.outOfServiceZones()).isZero();
    assertThat(view.scheduledCutZones()).isZero();
    assertThat(view.activeAlertsCount()).isEqualTo(3);
    assertThat(view.overallCondition()).isEqualTo(ServiceCondition.EXTERNAL_FAULT);
    assertThat(view.activeCuts()).isEmpty();
    assertThat(view.zones())
        .extracting(z -> z.serviceCondition())
        .containsExactly(
            ServiceCondition.LOW_PRESSURE,
            ServiceCondition.NORMAL_PRESSURE,
            ServiceCondition.EXTERNAL_FAULT,
            ServiceCondition.OTHER_FAULT);
    assertThat(view.zones()).allMatch(z -> tankId.equals(z.tankId()));
    assertThat(view.tanks())
        .hasSize(1)
        .first()
        .satisfies(
            t -> {
              assertThat(t.id()).isEqualTo(tankId);
              assertThat(t.code()).isEqualTo("CIST-1");
              assertThat(t.latitude()).isEqualTo(-31.6);
              assertThat(t.longitude()).isEqualTo(-60.7);
              assertThat(t.dataConfidence()).isEqualTo("ESTIMATED");
            });
  }

  @Test
  void derivesSupplyOutageAndScheduledCutConditions() {
    UUID zOut = UUID.randomUUID();
    UUID zCut = UUID.randomUUID();
    List<AlertSnapshot> alerts = List.of(alert(zOut, "OPEN", "OUT_OF_SERVICE", "LOW_LEVEL"));
    List<ScheduledCutSnapshot> cuts =
        List.of(
            new ScheduledCutSnapshot(
                UUID.randomUUID(),
                zCut,
                "Z-CUT",
                "Zona Corte",
                NOW.minusSeconds(60),
                NOW.plusSeconds(60),
                "Mantenimiento",
                "ACTIVE"));

    assertThat(
            ZoneStatusProjector.deriveServiceCondition(zOut, ServiceStatus.OUT_OF_SERVICE, alerts))
        .isEqualTo(ServiceCondition.SUPPLY_OUTAGE);
    assertThat(
            ZoneStatusProjector.deriveServiceCondition(zCut, ServiceStatus.SCHEDULED_CUT, alerts))
        .isEqualTo(ServiceCondition.SCHEDULED_CUT);
    assertThat(ZoneStatusProjector.deriveAlertCondition(alerts.get(0)))
        .isEqualTo(ServiceCondition.SUPPLY_OUTAGE);
    assertThat(
            ZoneStatusProjector.deriveAlertCondition(
                alert(zOut, "RESOLVED", "OUT_OF_SERVICE", "LOW_LEVEL")))
        .isEqualTo(ServiceCondition.NORMAL_PRESSURE);
    assertThat(ZoneStatusProjector.deriveOverallCondition(List.of(), List.of()))
        .isEqualTo(ServiceCondition.NORMAL_PRESSURE);
  }

  private static AlertSnapshot alert(UUID zoneId, String status, String derived) {
    return alert(zoneId, status, derived, "LOW_LEVEL");
  }

  private static AlertSnapshot alert(UUID zoneId, String status, String derived, String ruleType) {
    return new AlertSnapshot(
        UUID.randomUUID(),
        "TANK",
        UUID.randomUUID(),
        "CIST-SECRET",
        zoneId,
        "Z",
        "Zona",
        ruleType,
        "WARNING",
        status,
        derived,
        15.0,
        20.0,
        "internal msg",
        "public msg",
        NOW.minusSeconds(120),
        "RESOLVED".equals(status) ? NOW : null);
  }
}
