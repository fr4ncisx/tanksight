package ar.gob.santotome.tanksight.network.application.usecase;

import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateZoneCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateZoneCommand;
import ar.gob.santotome.tanksight.network.application.query.PagedView;
import ar.gob.santotome.tanksight.network.domain.event.NetworkChangedEventData;
import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import ar.gob.santotome.tanksight.network.domain.model.Zone;
import ar.gob.santotome.tanksight.network.domain.port.OutboxRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.TankRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.ZoneRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.service.NetworkDomainValidator;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class ZoneCatalogService {

  private final TankRepositoryPort tankRepository;
  private final ZoneRepositoryPort zoneRepository;
  private final OutboxRepositoryPort outboxRepository;
  private final Clock clock;
  private final int maxPageSize;

  public ZoneCatalogService(
      TankRepositoryPort tankRepository,
      ZoneRepositoryPort zoneRepository,
      OutboxRepositoryPort outboxRepository,
      Clock clock,
      int maxPageSize) {
    this.tankRepository = tankRepository;
    this.zoneRepository = zoneRepository;
    this.outboxRepository = outboxRepository;
    this.clock = clock;
    this.maxPageSize = maxPageSize;
  }

  public PagedView<Zone> listZones(int page, int size) {
    int safePage = Math.max(0, page);
    int safeSize = CatalogSupport.clampPageSize(size, maxPageSize);
    List<Zone> items = zoneRepository.findPage(safePage * safeSize, safeSize);
    return new PagedView<>(items, safePage, safeSize, zoneRepository.count());
  }

  public List<Zone> listAllActiveZones() {
    return zoneRepository.findAllActive();
  }

  public Zone createZone(CreateZoneCommand command) {
    String code = NetworkDomainValidator.normalizeCode(command.code());
    if (zoneRepository.findByCode(code).isPresent()) {
      throw new NetworkDomainException("ZONE_CODE_CONFLICT", "Zone code already exists", 409);
    }
    CatalogSupport.ensureTankExists(tankRepository, command.tankId());
    NetworkDomainValidator.validatePolygonGeoJson(command.polygonGeoJson());
    Instant now = Instant.now(clock);
    Zone saved =
        zoneRepository.save(
            new Zone(
                UUID.randomUUID(),
                code,
                command.name().trim(),
                command.tankId(),
                command.polygonGeoJson().trim(),
                command.active(),
                now,
                now));
    outboxRepository.append(
        new NetworkChangedEventData("ZONE", saved.id(), "CREATED", saved.tankId(), saved.id()),
        CatalogSupport.normalizeCorrelationId(command.correlationId()),
        now);
    return saved;
  }

  public Zone updateZone(UpdateZoneCommand command) {
    Zone existing =
        zoneRepository
            .findById(command.id())
            .orElseThrow(
                () -> new NetworkDomainException("ZONE_NOT_FOUND", "Zone not found", 404));
    UUID tankId = command.tankId() != null ? command.tankId() : existing.tankId();
    CatalogSupport.ensureTankExists(tankRepository, tankId);
    String geoJson =
        command.polygonGeoJson() != null
            ? command.polygonGeoJson().trim()
            : existing.polygonGeoJson();
    NetworkDomainValidator.validatePolygonGeoJson(geoJson);
    Instant now = Instant.now(clock);
    Zone updated =
        zoneRepository.update(
            new Zone(
                existing.id(),
                existing.code(),
                command.name() != null ? command.name().trim() : existing.name(),
                tankId,
                geoJson,
                command.active() != null ? command.active() : existing.active(),
                existing.createdAt(),
                now));
    outboxRepository.append(
        new NetworkChangedEventData(
            "ZONE", updated.id(), "UPDATED", updated.tankId(), updated.id()),
        CatalogSupport.normalizeCorrelationId(command.correlationId()),
        now);
    return updated;
  }
}
