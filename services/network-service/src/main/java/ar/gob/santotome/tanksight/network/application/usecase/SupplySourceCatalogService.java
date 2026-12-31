package ar.gob.santotome.tanksight.network.application.usecase;

import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateSupplySourceCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.UpdateSupplySourceCommand;
import ar.gob.santotome.tanksight.network.application.query.PagedView;
import ar.gob.santotome.tanksight.network.domain.event.NetworkChangedEventData;
import ar.gob.santotome.tanksight.network.domain.exception.NetworkDomainException;
import ar.gob.santotome.tanksight.network.domain.model.DataConfidence;
import ar.gob.santotome.tanksight.network.domain.model.SupplySource;
import ar.gob.santotome.tanksight.network.domain.port.OutboxRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.port.SupplySourceRepositoryPort;
import ar.gob.santotome.tanksight.network.domain.service.NetworkDomainValidator;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class SupplySourceCatalogService {

  private final SupplySourceRepositoryPort supplySourceRepository;
  private final OutboxRepositoryPort outboxRepository;
  private final Clock clock;
  private final int maxPageSize;

  public SupplySourceCatalogService(
      SupplySourceRepositoryPort supplySourceRepository,
      OutboxRepositoryPort outboxRepository,
      Clock clock,
      int maxPageSize) {
    this.supplySourceRepository = supplySourceRepository;
    this.outboxRepository = outboxRepository;
    this.clock = clock;
    this.maxPageSize = maxPageSize;
  }

  public PagedView<SupplySource> listSupplySources(int page, int size) {
    int safePage = Math.max(0, page);
    int safeSize = CatalogSupport.clampPageSize(size, maxPageSize);
    List<SupplySource> items = supplySourceRepository.findPage(safePage * safeSize, safeSize);
    return new PagedView<>(items, safePage, safeSize, supplySourceRepository.count());
  }

  public SupplySource createSupplySource(CreateSupplySourceCommand command) {
    String code = NetworkDomainValidator.normalizeCode(command.code());
    NetworkDomainValidator.validateSupplySourceInflow(command.nominalInflowM3h());
    if (supplySourceRepository.findByCode(code).isPresent()) {
      throw new NetworkDomainException(
          "SUPPLY_SOURCE_CODE_CONFLICT", "Supply source code already exists", 409);
    }
    Instant now = Instant.now(clock);
    SupplySource saved =
        supplySourceRepository.save(
            new SupplySource(
                UUID.randomUUID(),
                code,
                command.name().trim(),
                command.sourceType(),
                command.nominalInflowM3h(),
                command.dataConfidence() != null
                    ? command.dataConfidence()
                    : DataConfidence.ESTIMATED,
                command.active(),
                now,
                now));
    outboxRepository.append(
        new NetworkChangedEventData("SUPPLY_SOURCE", saved.id(), "CREATED", null, null),
        CatalogSupport.normalizeCorrelationId(command.correlationId()),
        now);
    return saved;
  }

  public SupplySource updateSupplySource(UpdateSupplySourceCommand command) {
    SupplySource existing =
        supplySourceRepository
            .findById(command.id())
            .orElseThrow(
                () ->
                    new NetworkDomainException(
                        "SUPPLY_SOURCE_NOT_FOUND", "Supply source not found", 404));
    double inflow =
        command.nominalInflowM3h() != null
            ? command.nominalInflowM3h()
            : existing.nominalInflowM3h();
    NetworkDomainValidator.validateSupplySourceInflow(inflow);
    Instant now = Instant.now(clock);
    SupplySource updated =
        supplySourceRepository.update(
            new SupplySource(
                existing.id(),
                existing.code(),
                command.name() != null ? command.name().trim() : existing.name(),
                command.sourceType() != null ? command.sourceType() : existing.sourceType(),
                inflow,
                command.dataConfidence() != null
                    ? command.dataConfidence()
                    : existing.dataConfidence(),
                command.active() != null ? command.active() : existing.active(),
                existing.createdAt(),
                now));
    outboxRepository.append(
        new NetworkChangedEventData("SUPPLY_SOURCE", updated.id(), "UPDATED", null, null),
        CatalogSupport.normalizeCorrelationId(command.correlationId()),
        now);
    return updated;
  }
}
