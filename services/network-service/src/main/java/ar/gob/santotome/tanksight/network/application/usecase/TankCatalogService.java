package ar.gob.santotome.tanksight.network.application.usecase;

import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateTankCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateTankCommand;
import ar.gob.santotome.tanksight.network.application.query.PagedView;
import ar.gob.santotome.tanksight.network.domain.event.NetworkChangedEventData;
import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import ar.gob.santotome.tanksight.network.domain.model.DataConfidence;
import ar.gob.santotome.tanksight.network.domain.model.Tank;
import ar.gob.santotome.tanksight.network.domain.model.TankGeometryType;
import ar.gob.santotome.tanksight.network.domain.port.OutboxRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.SupplySourceRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.TankRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.service.NetworkDomainValidator;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class TankCatalogService {

  private final SupplySourceRepositoryPort supplySourceRepository;
  private final TankRepositoryPort tankRepository;
  private final OutboxRepositoryPort outboxRepository;
  private final Clock clock;
  private final int maxPageSize;

  public TankCatalogService(
      SupplySourceRepositoryPort supplySourceRepository,
      TankRepositoryPort tankRepository,
      OutboxRepositoryPort outboxRepository,
      Clock clock,
      int maxPageSize) {
    this.supplySourceRepository = supplySourceRepository;
    this.tankRepository = tankRepository;
    this.outboxRepository = outboxRepository;
    this.clock = clock;
    this.maxPageSize = maxPageSize;
  }

  public PagedView<Tank> listTanks(int page, int size) {
    int safePage = Math.max(0, page);
    int safeSize = CatalogSupport.clampPageSize(size, maxPageSize);
    List<Tank> items = tankRepository.findPage(safePage * safeSize, safeSize);
    return new PagedView<>(items, safePage, safeSize, tankRepository.count());
  }

  public Tank getTank(UUID tankId) {
    return tankRepository
        .findById(tankId)
        .orElseThrow(() -> new NetworkDomainException("TANK_NOT_FOUND", "Tank not found", 404));
  }

  public List<Tank> listAllActiveTanks() {
    return tankRepository.findAllActive();
  }

  public Tank createTank(CreateTankCommand command) {
    String code = NetworkDomainValidator.normalizeCode(command.code());
    if (tankRepository.findByCode(code).isPresent()) {
      throw new NetworkDomainException("TANK_CODE_CONFLICT", "Tank code already exists", 409);
    }
    CatalogSupport.ensureSupplySourceExists(supplySourceRepository, command.supplySourceId());
    if (command.upstreamTankId() != null) {
      CatalogSupport.ensureTankExists(tankRepository, command.upstreamTankId());
    }
    double capacity =
        NetworkDomainValidator.computeAndValidateCapacityM3(
            command.geometryType(),
            command.radiusMeters(),
            command.baseAreaM2(),
            command.maxHeightMeters());
    NetworkDomainValidator.validateCoordinates(command.latitude(), command.longitude());
    NetworkDomainValidator.validateBaselines(
        command.baselineInflowM3h(), command.baselineOutflowM3h());
    Instant now = Instant.now(clock);
    Tank saved =
        tankRepository.save(
            new Tank(
                UUID.randomUUID(),
                code,
                command.name().trim(),
                command.geometryType(),
                command.radiusMeters(),
                command.baseAreaM2(),
                command.maxHeightMeters(),
                capacity,
                command.latitude(),
                command.longitude(),
                command.baselineInflowM3h(),
                command.baselineOutflowM3h(),
                command.supplySourceId(),
                command.upstreamTankId(),
                command.dataConfidence() != null
                    ? command.dataConfidence()
                    : DataConfidence.ESTIMATED,
                command.active(),
                now,
                now));
    outboxRepository.append(
        new NetworkChangedEventData("TANK", saved.id(), "CREATED", saved.id(), null),
        CatalogSupport.normalizeCorrelationId(command.correlationId()),
        now);
    return saved;
  }

  public Tank updateTank(UpdateTankCommand command) {
    Tank existing = getTank(command.id());
    TankGeometryType geometryType =
        command.geometryType() != null ? command.geometryType() : existing.geometryType();
    Double radius =
        command.geometryType() != null
            ? command.radiusMeters()
            : (command.radiusMeters() != null ? command.radiusMeters() : existing.radiusMeters());
    Double baseArea =
        command.geometryType() != null
            ? command.baseAreaM2()
            : (command.baseAreaM2() != null ? command.baseAreaM2() : existing.baseAreaM2());
    double maxHeight =
        command.maxHeightMeters() != null ? command.maxHeightMeters() : existing.maxHeightMeters();
    double capacity =
        NetworkDomainValidator.computeAndValidateCapacityM3(
            geometryType, radius, baseArea, maxHeight);
    double lat = command.latitude() != null ? command.latitude() : existing.latitude();
    double lng = command.longitude() != null ? command.longitude() : existing.longitude();
    NetworkDomainValidator.validateCoordinates(lat, lng);
    double inflow =
        command.baselineInflowM3h() != null
            ? command.baselineInflowM3h()
            : existing.baselineInflowM3h();
    double outflow =
        command.baselineOutflowM3h() != null
            ? command.baselineOutflowM3h()
            : existing.baselineOutflowM3h();
    NetworkDomainValidator.validateBaselines(inflow, outflow);
    UUID supplySourceId =
        command.supplySourceId() != null ? command.supplySourceId() : existing.supplySourceId();
    CatalogSupport.ensureSupplySourceExists(supplySourceRepository, supplySourceId);
    UUID upstreamTankId =
        command.clearUpstreamTank()
            ? null
            : (command.upstreamTankId() != null
                ? command.upstreamTankId()
                : existing.upstreamTankId());
    NetworkDomainValidator.validateUpstreamTank(existing.id(), upstreamTankId);
    if (upstreamTankId != null) {
      CatalogSupport.ensureTankExists(tankRepository, upstreamTankId);
    }
    Instant now = Instant.now(clock);
    Tank updated =
        tankRepository.update(
            new Tank(
                existing.id(),
                existing.code(),
                command.name() != null ? command.name().trim() : existing.name(),
                geometryType,
                radius,
                baseArea,
                maxHeight,
                capacity,
                lat,
                lng,
                inflow,
                outflow,
                supplySourceId,
                upstreamTankId,
                command.dataConfidence() != null
                    ? command.dataConfidence()
                    : existing.dataConfidence(),
                command.active() != null ? command.active() : existing.active(),
                existing.createdAt(),
                now));
    outboxRepository.append(
        new NetworkChangedEventData("TANK", updated.id(), "UPDATED", updated.id(), null),
        CatalogSupport.normalizeCorrelationId(command.correlationId()),
        now);
    return updated;
  }
}
