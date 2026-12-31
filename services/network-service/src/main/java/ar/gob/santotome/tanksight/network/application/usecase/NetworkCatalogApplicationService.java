package ar.gob.santotome.tanksight.network.application.usecase;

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
import ar.gob.santotome.tanksight.network.application.port.NetworkCatalogUseCase;
import ar.gob.santotome.tanksight.network.application.query.PagedView;
import ar.gob.santotome.tanksight.network.application.query.PublicScheduledCutView;
import ar.gob.santotome.tanksight.network.domain.model.AlertRule;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCut;
import ar.gob.santotome.tanksight.network.domain.model.SupplySource;
import ar.gob.santotome.tanksight.network.domain.model.Tank;
import ar.gob.santotome.tanksight.network.domain.model.Zone;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class NetworkCatalogApplicationService implements NetworkCatalogUseCase {

  private final SupplySourceCatalogService supplySourceCatalogService;
  private final TankCatalogService tankCatalogService;
  private final ZoneCatalogService zoneCatalogService;
  private final AlertRuleCatalogService alertRuleCatalogService;
  private final ScheduledCutCatalogService scheduledCutCatalogService;

  public NetworkCatalogApplicationService(
      SupplySourceCatalogService supplySourceCatalogService,
      TankCatalogService tankCatalogService,
      ZoneCatalogService zoneCatalogService,
      AlertRuleCatalogService alertRuleCatalogService,
      ScheduledCutCatalogService scheduledCutCatalogService) {
    this.supplySourceCatalogService = supplySourceCatalogService;
    this.tankCatalogService = tankCatalogService;
    this.zoneCatalogService = zoneCatalogService;
    this.alertRuleCatalogService = alertRuleCatalogService;
    this.scheduledCutCatalogService = scheduledCutCatalogService;
  }

  @Override
  public PagedView<SupplySource> listSupplySources(int page, int size) {
    return supplySourceCatalogService.listSupplySources(page, size);
  }

  @Override
  @Transactional
  public SupplySource createSupplySource(CreateSupplySourceCommand command) {
    return supplySourceCatalogService.createSupplySource(command);
  }

  @Override
  @Transactional
  public SupplySource updateSupplySource(UpdateSupplySourceCommand command) {
    return supplySourceCatalogService.updateSupplySource(command);
  }

  @Override
  public PagedView<Tank> listTanks(int page, int size) {
    return tankCatalogService.listTanks(page, size);
  }

  @Override
  public Tank getTank(UUID tankId) {
    return tankCatalogService.getTank(tankId);
  }

  @Override
  public List<Tank> listAllActiveTanks() {
    return tankCatalogService.listAllActiveTanks();
  }

  @Override
  @Transactional
  public Tank createTank(CreateTankCommand command) {
    return tankCatalogService.createTank(command);
  }

  @Override
  @Transactional
  public Tank updateTank(UpdateTankCommand command) {
    return tankCatalogService.updateTank(command);
  }

  @Override
  public PagedView<Zone> listZones(int page, int size) {
    return zoneCatalogService.listZones(page, size);
  }

  @Override
  public List<Zone> listAllActiveZones() {
    return zoneCatalogService.listAllActiveZones();
  }

  @Override
  @Transactional
  public Zone createZone(CreateZoneCommand command) {
    return zoneCatalogService.createZone(command);
  }

  @Override
  @Transactional
  public Zone updateZone(UpdateZoneCommand command) {
    return zoneCatalogService.updateZone(command);
  }

  @Override
  public PagedView<AlertRule> listAlertRules(int page, int size) {
    return alertRuleCatalogService.listAlertRules(page, size);
  }

  @Override
  public List<AlertRule> listAllEnabledAlertRules() {
    return alertRuleCatalogService.listAllEnabledAlertRules();
  }

  @Override
  @Transactional
  public AlertRule createAlertRule(CreateAlertRuleCommand command) {
    return alertRuleCatalogService.createAlertRule(command);
  }

  @Override
  @Transactional
  public AlertRule updateAlertRule(UpdateAlertRuleCommand command) {
    return alertRuleCatalogService.updateAlertRule(command);
  }

  @Override
  public PagedView<PublicScheduledCutView> listPublicScheduledCuts(
      int page, int size, boolean activeOnly) {
    return scheduledCutCatalogService.listPublicScheduledCuts(page, size, activeOnly);
  }

  @Override
  public PagedView<ScheduledCut> listScheduledCuts(int page, int size, boolean activeOnly) {
    return scheduledCutCatalogService.listScheduledCuts(page, size, activeOnly);
  }

  @Override
  public List<ScheduledCut> listAllActiveScheduledCuts() {
    return scheduledCutCatalogService.listAllActiveScheduledCuts();
  }

  @Override
  @Transactional
  public ScheduledCut createScheduledCut(CreateScheduledCutCommand command) {
    return scheduledCutCatalogService.createScheduledCut(command);
  }

  @Override
  @Transactional
  public ScheduledCut updateScheduledCut(UpdateScheduledCutCommand command) {
    return scheduledCutCatalogService.updateScheduledCut(command);
  }

  @Override
  @Transactional
  public void cancelScheduledCut(UUID cutId, String correlationId) {
    scheduledCutCatalogService.cancelScheduledCut(cutId, correlationId);
  }
}
