package ar.gob.santotome.tanksight.network.infrastructure.config;

import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateAlertRuleCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateScheduledCutCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateSupplySourceCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateTankCommand;
import ar.gob.santotome.tanksight.network.application.command.NetworkCommands.CreateZoneCommand;
import ar.gob.santotome.tanksight.network.application.port.NetworkCatalogUseCase;
import ar.gob.santotome.tanksight.network.domain.model.AlertRuleType;
import ar.gob.santotome.tanksight.network.domain.model.AlertSeverity;
import ar.gob.santotome.tanksight.network.domain.model.DataConfidence;
import ar.gob.santotome.tanksight.network.domain.model.SupplySource;
import ar.gob.santotome.tanksight.network.domain.model.SupplySourceType;
import ar.gob.santotome.tanksight.network.domain.model.Tank;
import ar.gob.santotome.tanksight.network.domain.model.TankGeometryType;
import ar.gob.santotome.tanksight.network.domain.model.Zone;
import ar.gob.santotome.tanksight.network.domain.port.SupplySourceRepositoryPort;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class NetworkSeedLoader implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(NetworkSeedLoader.class);

  private final NetworkProperties properties;
  private final SupplySourceRepositoryPort supplySourceRepository;
  private final NetworkCatalogUseCase catalogUseCase;
  private final JsonMapper jsonMapper;
  private final Clock clock;

  public NetworkSeedLoader(
      NetworkProperties properties,
      SupplySourceRepositoryPort supplySourceRepository,
      NetworkCatalogUseCase catalogUseCase,
      JsonMapper jsonMapper,
      Clock clock) {
    this.properties = properties;
    this.supplySourceRepository = supplySourceRepository;
    this.catalogUseCase = catalogUseCase;
    this.jsonMapper = jsonMapper;
    this.clock = clock;
  }

  @Override
  public void run(ApplicationArguments args) throws Exception {
    if (!properties.seedEnabled()) {
      return;
    }
    if (supplySourceRepository.count() > 0) {
      return;
    }
    Path path = Path.of(properties.seedPath());
    if (!Files.exists(path)) {
      throw new IllegalStateException("Network seed file not found: " + path);
    }
    JsonNode root = jsonMapper.readTree(Files.readString(path));
    String correlationId = "seed-bootstrap";

    Map<String, UUID> sourceIds = new HashMap<>();
    for (JsonNode node : root.path("supplySources")) {
      SupplySource saved =
          catalogUseCase.createSupplySource(
              new CreateSupplySourceCommand(
                  node.get("code").asText(),
                  node.get("name").asText(),
                  SupplySourceType.valueOf(node.get("sourceType").asText()),
                  node.get("nominalInflowM3h").asDouble(),
                  DataConfidence.valueOf(node.get("dataConfidence").asText()),
                  node.path("active").asBoolean(true),
                  correlationId));
      sourceIds.put(saved.code(), saved.id());
    }

    Map<String, UUID> tankIds = new HashMap<>();
    for (JsonNode node : root.path("tanks")) {
      String upstreamCode =
          node.hasNonNull("upstreamTankCode") ? node.get("upstreamTankCode").asText() : null;
      Tank saved =
          catalogUseCase.createTank(
              new CreateTankCommand(
                  node.get("code").asText(),
                  node.get("name").asText(),
                  TankGeometryType.valueOf(node.get("geometryType").asText()),
                  node.hasNonNull("radiusMeters") ? node.get("radiusMeters").asDouble() : null,
                  node.hasNonNull("baseAreaM2") ? node.get("baseAreaM2").asDouble() : null,
                  node.get("maxHeightMeters").asDouble(),
                  node.get("latitude").asDouble(),
                  node.get("longitude").asDouble(),
                  node.get("baselineInflowM3h").asDouble(),
                  node.get("baselineOutflowM3h").asDouble(),
                  sourceIds.get(node.get("supplySourceCode").asText()),
                  upstreamCode != null ? tankIds.get(upstreamCode) : null,
                  DataConfidence.valueOf(node.get("dataConfidence").asText()),
                  node.path("active").asBoolean(true),
                  correlationId));
      tankIds.put(saved.code(), saved.id());
    }

    Map<String, UUID> zoneIds = new HashMap<>();
    for (JsonNode node : root.path("zones")) {
      Zone saved =
          catalogUseCase.createZone(
              new CreateZoneCommand(
                  node.get("code").asText(),
                  node.get("name").asText(),
                  tankIds.get(node.get("tankCode").asText()),
                  node.get("polygonGeoJson").asText(),
                  node.path("active").asBoolean(true),
                  correlationId));
      zoneIds.put(saved.code(), saved.id());
    }

    for (JsonNode node : root.path("alertRules")) {
      String tankCode = node.hasNonNull("tankCode") ? node.get("tankCode").asText() : null;
      catalogUseCase.createAlertRule(
          new CreateAlertRuleCommand(
              AlertRuleType.valueOf(node.get("ruleType").asText()),
              tankCode != null ? tankIds.get(tankCode) : null,
              node.get("thresholdValue").asDouble(),
              node.hasNonNull("windowMinutes") ? node.get("windowMinutes").asInt() : null,
              node.get("confirmationReadings").asInt(),
              AlertSeverity.valueOf(node.get("severity").asText()),
              node.path("enabled").asBoolean(true),
              correlationId));
    }

    Instant now = Instant.now(clock);
    for (JsonNode node : root.path("scheduledCuts")) {
      UUID zoneId = zoneIds.get(node.get("zoneCode").asText());
      Instant startsAt = now.plus(node.get("offsetStartHours").asLong(), ChronoUnit.HOURS);
      Instant endsAt = startsAt.plus(node.get("durationHours").asLong(), ChronoUnit.HOURS);
      catalogUseCase.createScheduledCut(
          new CreateScheduledCutCommand(
              zoneId, startsAt, endsAt, node.get("reason").asText(), correlationId));
    }

    log.info(
        "Seeded Santo Tome network topology: {} supply sources, {} tanks, {} zones",
        sourceIds.size(),
        tankIds.size(),
        zoneIds.size());
  }
}
