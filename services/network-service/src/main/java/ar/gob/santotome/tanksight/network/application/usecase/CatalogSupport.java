package ar.gob.santotome.tanksight.network.application.usecase;

import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import ar.gob.santotome.tanksight.network.domain.port.SupplySourceRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.TankRepositoryPort;
import java.util.UUID;

final class CatalogSupport {

  private CatalogSupport() {}

  static int clampPageSize(int requested, int maxPageSize) {
    if (requested < 1) {
      return Math.min(20, maxPageSize);
    }
    return Math.min(requested, maxPageSize);
  }

  static String normalizeCorrelationId(String correlationId) {
    return (correlationId == null || correlationId.isBlank())
        ? UUID.randomUUID().toString()
        : correlationId.trim();
  }

  static void ensureSupplySourceExists(
      SupplySourceRepositoryPort supplySourceRepository, UUID supplySourceId) {
    if (supplySourceId == null || supplySourceRepository.findById(supplySourceId).isEmpty()) {
      throw new NetworkDomainException(
          "SUPPLY_SOURCE_NOT_FOUND", "Supply source not found", 404);
    }
  }

  static void ensureTankExists(TankRepositoryPort tankRepository, UUID tankId) {
    if (tankId == null || tankRepository.findById(tankId).isEmpty()) {
      throw new NetworkDomainException("TANK_NOT_FOUND", "Tank not found", 404);
    }
  }
}
