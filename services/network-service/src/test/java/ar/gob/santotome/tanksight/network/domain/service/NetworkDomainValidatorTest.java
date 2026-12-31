package ar.gob.santotome.tanksight.network.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import ar.gob.santotome.tanksight.network.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.network.domain.model.TankGeometryType;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NetworkDomainValidatorTest {

  @Test
  void normalizesCodesAndCalculatesCapacitiesForBothGeometries() {
    assertThat(NetworkDomainValidator.normalizeCode("  cist-norte ")).isEqualTo("CIST-NORTE");
    assertThat(
            NetworkDomainValidator.computeAndValidateCapacityM3(
                TankGeometryType.CYLINDRICAL, 5.0, null, 4.0))
        .isEqualTo(314.16);
    assertThat(
            NetworkDomainValidator.computeAndValidateCapacityM3(
                TankGeometryType.PRISMATIC, null, 250.0, 4.0))
        .isEqualTo(1000.0);
  }

  @Test
  void rejectsInvalidCodesGeometriesCoordinatesBaselinesAndUpstream() {
    UUID id = UUID.randomUUID();
    assertThatThrownBy(() -> NetworkDomainValidator.normalizeCode("  "))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.normalizeCode(null))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.computeAndValidateCapacityM3(null, 1.0, null, 1.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> NetworkDomainValidator.computeAndValidateCapacityM3(TankGeometryType.CYLINDRICAL, 1.0, null, 0.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> NetworkDomainValidator.computeAndValidateCapacityM3(TankGeometryType.CYLINDRICAL, 1.0, null, Double.NaN))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> NetworkDomainValidator.computeAndValidateCapacityM3(TankGeometryType.CYLINDRICAL, null, null, 4.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> NetworkDomainValidator.computeAndValidateCapacityM3(TankGeometryType.CYLINDRICAL, 0.0, null, 4.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> NetworkDomainValidator.computeAndValidateCapacityM3(TankGeometryType.CYLINDRICAL, Double.POSITIVE_INFINITY, null, 4.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> NetworkDomainValidator.computeAndValidateCapacityM3(TankGeometryType.CYLINDRICAL, 2.0, 5.0, 4.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> NetworkDomainValidator.computeAndValidateCapacityM3(TankGeometryType.PRISMATIC, null, null, 4.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> NetworkDomainValidator.computeAndValidateCapacityM3(TankGeometryType.PRISMATIC, null, -2.0, 4.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> NetworkDomainValidator.computeAndValidateCapacityM3(TankGeometryType.PRISMATIC, null, Double.NaN, 4.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(
            () -> NetworkDomainValidator.computeAndValidateCapacityM3(TankGeometryType.PRISMATIC, 2.0, 5.0, 4.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateCoordinates(-95.0, -60.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateCoordinates(95.0, -60.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateCoordinates(Double.NaN, -60.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateCoordinates(-31.6, 200.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateCoordinates(-31.6, -200.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateCoordinates(-31.6, Double.NaN))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateBaselines(-1.0, 10.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateBaselines(Double.NaN, 10.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateBaselines(10.0, -1.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateBaselines(10.0, Double.NaN))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateUpstreamTank(id, id))
        .isInstanceOf(NetworkDomainException.class);
    assertThatCode(() -> NetworkDomainValidator.validateUpstreamTank(null, id))
        .doesNotThrowAnyException();
    assertThatCode(() -> NetworkDomainValidator.validateUpstreamTank(id, UUID.randomUUID()))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> NetworkDomainValidator.validateSupplySourceInflow(0.0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateSupplySourceInflow(Double.NaN))
        .isInstanceOf(NetworkDomainException.class);
  }

  @Test
  void validatesPolygonsAlertRulesAndCutWindows() {
    assertThatCode(
            () ->
                NetworkDomainValidator.validatePolygonGeoJson(
                    "{\"type\":\"Polygon\",\"coordinates\":[]}"))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> NetworkDomainValidator.validatePolygonGeoJson("{\"type\":\"Point\"}"))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validatePolygonGeoJson(null))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validatePolygonGeoJson("   "))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validatePolygonGeoJson("{\"type\":\"Polygon\"}"))
        .isInstanceOf(NetworkDomainException.class);

    assertThatCode(() -> NetworkDomainValidator.validateAlertRule(AlertRuleType.CRITICAL_LEVEL, 20, null, 2))
        .doesNotThrowAnyException();
    assertThatCode(() -> NetworkDomainValidator.validateAlertRule(AlertRuleType.LOW_ETA, 180, null, 1))
        .doesNotThrowAnyException();
    assertThatCode(() -> NetworkDomainValidator.validateAlertRule(AlertRuleType.COMPLAINT_CLUSTER, 5, 30, 1))
        .doesNotThrowAnyException();

    assertThatThrownBy(() -> NetworkDomainValidator.validateAlertRule(null, 10, null, 1))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateAlertRule(AlertRuleType.LOW_ETA, 0, null, 1))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateAlertRule(AlertRuleType.LOW_ETA, Double.NaN, null, 1))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateAlertRule(AlertRuleType.LOW_ETA, 10, null, 0))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateAlertRule(AlertRuleType.LOW_INFLOW, 120, null, 1))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateAlertRule(AlertRuleType.COMPLAINT_CLUSTER, 0.5, 30, 1))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateAlertRule(AlertRuleType.COMPLAINT_CLUSTER, 5, null, 1))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateAlertRule(AlertRuleType.COMPLAINT_CLUSTER, 5, 0, 1))
        .isInstanceOf(NetworkDomainException.class);

    Instant now = Instant.parse("2026-12-25T12:00:00Z");
    assertThatCode(() -> NetworkDomainValidator.validateScheduledCutWindow(now, now.plusSeconds(60), "Obra"))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> NetworkDomainValidator.validateScheduledCutWindow(null, now, "Obra"))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateScheduledCutWindow(now, null, "Obra"))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateScheduledCutWindow(now, now, "Obra"))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateScheduledCutWindow(now, now.plusSeconds(60), null))
        .isInstanceOf(NetworkDomainException.class);
    assertThatThrownBy(() -> NetworkDomainValidator.validateScheduledCutWindow(now, now.plusSeconds(60), "  "))
        .isInstanceOf(NetworkDomainException.class);
  }
}
