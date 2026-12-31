package ar.gob.santotome.tanksight.telemetry.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ar.gob.santotome.tanksight.telemetry.domain.exception.TelemetryDomainException;
import ar.gob.santotome.tanksight.telemetry.domain.model.TankGeometryType;
import ar.gob.santotome.tanksight.telemetry.domain.model.TankSpec;
import ar.gob.santotome.tanksight.telemetry.domain.model.TelemetryReading;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HydraulicEngineTest {

  private static final Instant NOW = Instant.parse("2026-12-25T12:00:00Z");

  @Test
  void computesCylindricalVolumeLevelPctFlowsAndFiniteEta() {
    TankSpec tank =
        new TankSpec(
            UUID.randomUUID(),
            "TANK-CYL",
            TankGeometryType.CYLINDRICAL,
            5.0,
            null,
            4.0,
            314.16,
            100.0,
            90.0,
            true);

    TelemetryReading reading = HydraulicEngine.compute(tank, NOW, 36.0, 72.0, 2.0, "  sim  ", NOW);

    assertThat(reading.levelPct()).isEqualTo(50.0);
    assertThat(reading.volumeM3()).isEqualTo(157.08);
    assertThat(reading.inflowLs()).isEqualTo(10.0);
    assertThat(reading.outflowLs()).isEqualTo(20.0);
    assertThat(reading.netFlowM3h()).isEqualTo(-36.0);
    assertThat(reading.etaMinutes()).isEqualTo(261.8);
    assertThat(reading.source()).isEqualTo("sim");
  }

  @Test
  void computesPrismaticVolumeInfiniteEtaAndZeroLevelEtaZero() {
    TankSpec tank =
        new TankSpec(
            UUID.randomUUID(),
            "CIST-PRISM",
            TankGeometryType.PRISMATIC,
            null,
            200.0,
            5.0,
            1000.0,
            100.0,
            90.0,
            true);

    TelemetryReading balanced = HydraulicEngine.compute(tank, NOW, 100.0, 100.0, 5.0, null, NOW);
    assertThat(balanced.levelPct()).isEqualTo(100.0);
    assertThat(balanced.volumeM3()).isEqualTo(1000.0);
    assertThat(balanced.etaMinutes()).isNull();
    assertThat(balanced.source()).isEqualTo("simulator");

    TelemetryReading empty = HydraulicEngine.compute(tank, NOW, 10.0, 50.0, 0.0, "   ", NOW);
    assertThat(empty.levelPct()).isEqualTo(0.0);
    assertThat(empty.volumeM3()).isEqualTo(0.0);
    assertThat(empty.etaMinutes()).isEqualTo(0.0);
    assertThat(empty.source()).isEqualTo("simulator");
  }

  @Test
  void rejectsInvalidSamplesInactiveTankAndBrokenGeometry() {
    TankSpec inactive =
        new TankSpec(
            UUID.randomUUID(), "OLD", TankGeometryType.CYLINDRICAL, 5.0, null, 4.0, 314.16, 10, 10, false);
    TankSpec badCyl =
        new TankSpec(
            UUID.randomUUID(), "BC", TankGeometryType.CYLINDRICAL, 0.0, null, 4.0, 314.16, 10, 10, true);
    TankSpec badPrism =
        new TankSpec(
            UUID.randomUUID(), "BP", TankGeometryType.PRISMATIC, null, -1.0, 4.0, 314.16, 10, 10, true);
    TankSpec valid =
        new TankSpec(
            UUID.randomUUID(), "OK", TankGeometryType.PRISMATIC, null, 100.0, 4.0, 400.0, 10, 10, true);

    assertThatThrownBy(() -> HydraulicEngine.compute(null, NOW, 1, 1, 1, "s", NOW))
        .isInstanceOf(TelemetryDomainException.class);
    assertThatThrownBy(() -> HydraulicEngine.compute(inactive, NOW, 1, 1, 1, "s", NOW))
        .isInstanceOf(TelemetryDomainException.class);
    assertThatThrownBy(() -> HydraulicEngine.compute(valid, null, 1, 1, 1, "s", NOW))
        .isInstanceOf(TelemetryDomainException.class);
    assertThatThrownBy(() -> HydraulicEngine.compute(valid, NOW, -1, 1, 1, "s", NOW))
        .isInstanceOf(TelemetryDomainException.class);
    assertThatThrownBy(() -> HydraulicEngine.compute(valid, NOW, Double.NaN, 1, 1, "s", NOW))
        .isInstanceOf(TelemetryDomainException.class);
    assertThatThrownBy(() -> HydraulicEngine.compute(valid, NOW, 1, -2, 1, "s", NOW))
        .isInstanceOf(TelemetryDomainException.class);
    assertThatThrownBy(() -> HydraulicEngine.compute(valid, NOW, 1, 1, -0.1, "s", NOW))
        .isInstanceOf(TelemetryDomainException.class);
    assertThatThrownBy(() -> HydraulicEngine.compute(valid, NOW, 1, 1, 5.0, "s", NOW))
        .isInstanceOf(TelemetryDomainException.class);
    assertThatThrownBy(() -> HydraulicEngine.compute(badCyl, NOW, 1, 1, 1, "s", NOW))
        .isInstanceOf(TelemetryDomainException.class);
    assertThatThrownBy(() -> HydraulicEngine.compute(badPrism, NOW, 1, 1, 1, "s", NOW))
        .isInstanceOf(TelemetryDomainException.class);
  }
}
