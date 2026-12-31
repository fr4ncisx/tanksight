package ar.gob.santotome.tanksight.network.application.usecase;

import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateScheduledCutCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateScheduledCutCommand;
import ar.gob.santotome.tanksight.network.application.query.PagedView;
import ar.gob.santotome.tanksight.network.application.query.PublicScheduledCutView;
import ar.gob.santotome.tanksight.network.domain.event.NetworkChangedEventData;
import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCut;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCutStatus;
import ar.gob.santotome.tanksight.network.domain.model.Zone;
import ar.gob.santotome.tanksight.network.domain.port.OutboxRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.ScheduledCutRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.ZoneRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.service.NetworkDomainValidator;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class ScheduledCutCatalogService {

  private final ZoneRepositoryPort zoneRepository;
  private final ScheduledCutRepositoryPort scheduledCutRepository;
  private final OutboxRepositoryPort outboxRepository;
  private final Clock clock;
  private final int maxPageSize;

  public ScheduledCutCatalogService(
      ZoneRepositoryPort zoneRepository,
      ScheduledCutRepositoryPort scheduledCutRepository,
      OutboxRepositoryPort outboxRepository,
      Clock clock,
      int maxPageSize) {
    this.zoneRepository = zoneRepository;
    this.scheduledCutRepository = scheduledCutRepository;
    this.outboxRepository = outboxRepository;
    this.clock = clock;
    this.maxPageSize = maxPageSize;
  }

  public PagedView<PublicScheduledCutView> listPublicScheduledCuts(
      int page, int size, boolean activeOnly) {
    Instant now = Instant.now(clock);
    PagedView<ScheduledCut> cuts = listScheduledCuts(page, size, activeOnly);
    List<PublicScheduledCutView> views =
        cuts.items().stream()
            .map(
                cut ->
                    new PublicScheduledCutView(
                        cut.id(),
                        cut.zoneId(),
                        cut.zoneCode(),
                        cut.zoneName(),
                        cut.startsAt(),
                        cut.endsAt(),
                        cut.reason(),
                        cut.effectiveStatus(now)))
            .toList();
    return new PagedView<>(views, cuts.page(), cuts.size(), cuts.totalElements());
  }

  public PagedView<ScheduledCut> listScheduledCuts(int page, int size, boolean activeOnly) {
    int safePage = Math.max(0, page);
    int safeSize = CatalogSupport.clampPageSize(size, maxPageSize);
    Instant now = Instant.now(clock);
    List<ScheduledCut> items =
        scheduledCutRepository.findPage(safePage * safeSize, safeSize, activeOnly, now).stream()
            .map(cut -> withEffectiveStatus(cut, now))
            .toList();
    return new PagedView<>(
        items, safePage, safeSize, scheduledCutRepository.count(activeOnly, now));
  }

  public List<ScheduledCut> listAllActiveScheduledCuts() {
    Instant now = Instant.now(clock);
    return scheduledCutRepository.findAllActive(now).stream()
        .map(cut -> withEffectiveStatus(cut, now))
        .toList();
  }

  public ScheduledCut createScheduledCut(CreateScheduledCutCommand command) {
    Zone zone =
        zoneRepository
            .findById(command.zoneId())
            .orElseThrow(
                () -> new NetworkDomainException("ZONE_NOT_FOUND", "Zone not found", 404));
    NetworkDomainValidator.validateScheduledCutWindow(
        command.startsAt(), command.endsAt(), command.reason());
    Instant now = Instant.now(clock);
    ScheduledCutStatus status =
        now.isBefore(command.startsAt())
            ? ScheduledCutStatus.SCHEDULED
            : (!now.isAfter(command.endsAt())
                ? ScheduledCutStatus.ACTIVE
                : ScheduledCutStatus.COMPLETED);
    ScheduledCut saved =
        scheduledCutRepository.save(
            new ScheduledCut(
                UUID.randomUUID(),
                zone.id(),
                zone.code(),
                zone.name(),
                command.startsAt(),
                command.endsAt(),
                command.reason().trim(),
                status,
                now,
                now));
    outboxRepository.append(
        new NetworkChangedEventData(
            "SCHEDULED_CUT", saved.id(), "CREATED", zone.tankId(), zone.id()),
        CatalogSupport.normalizeCorrelationId(command.correlationId()),
        now);
    return saved;
  }

  public ScheduledCut updateScheduledCut(UpdateScheduledCutCommand command) {
    ScheduledCut existing =
        scheduledCutRepository
            .findById(command.id())
            .orElseThrow(
                () ->
                    new NetworkDomainException(
                        "SCHEDULED_CUT_NOT_FOUND", "Scheduled cut not found", 404));
    Instant startsAt = command.startsAt() != null ? command.startsAt() : existing.startsAt();
    Instant endsAt = command.endsAt() != null ? command.endsAt() : existing.endsAt();
    String reason = command.reason() != null ? command.reason().trim() : existing.reason();
    NetworkDomainValidator.validateScheduledCutWindow(startsAt, endsAt, reason);
    ScheduledCutStatus status = command.status() != null ? command.status() : existing.status();
    Instant now = Instant.now(clock);
    ScheduledCut updated =
        scheduledCutRepository.update(
            new ScheduledCut(
                existing.id(),
                existing.zoneId(),
                existing.zoneCode(),
                existing.zoneName(),
                startsAt,
                endsAt,
                reason,
                status,
                existing.createdAt(),
                now));
    outboxRepository.append(
        new NetworkChangedEventData(
            "SCHEDULED_CUT", updated.id(), "UPDATED", null, updated.zoneId()),
        CatalogSupport.normalizeCorrelationId(command.correlationId()),
        now);
    return withEffectiveStatus(updated, now);
  }

  public void cancelScheduledCut(UUID cutId, String correlationId) {
    ScheduledCut existing =
        scheduledCutRepository
            .findById(cutId)
            .orElseThrow(
                () ->
                    new NetworkDomainException(
                        "SCHEDULED_CUT_NOT_FOUND", "Scheduled cut not found", 404));
    Instant now = Instant.now(clock);
    scheduledCutRepository.update(
        new ScheduledCut(
            existing.id(),
            existing.zoneId(),
            existing.zoneCode(),
            existing.zoneName(),
            existing.startsAt(),
            existing.endsAt(),
            existing.reason(),
            ScheduledCutStatus.CANCELLED,
            existing.createdAt(),
            now));
    outboxRepository.append(
        new NetworkChangedEventData(
            "SCHEDULED_CUT", existing.id(), "DELETED", null, existing.zoneId()),
        CatalogSupport.normalizeCorrelationId(correlationId),
        now);
  }

  private static ScheduledCut withEffectiveStatus(ScheduledCut cut, Instant now) {
    return new ScheduledCut(
        cut.id(),
        cut.zoneId(),
        cut.zoneCode(),
        cut.zoneName(),
        cut.startsAt(),
        cut.endsAt(),
        cut.reason(),
        cut.effectiveStatus(now),
        cut.createdAt(),
        cut.updatedAt());
  }
}
