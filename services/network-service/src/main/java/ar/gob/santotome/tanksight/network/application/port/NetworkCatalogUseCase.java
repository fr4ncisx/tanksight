package ar.gob.santotome.tanksight.network.application.port;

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
import ar.gob.santotome.tanksight.network.application.query.PagedView;
import ar.gob.santotome.tanksight.network.application.query.PublicScheduledCutView;
import ar.gob.santotome.tanksight.network.domain.model.AlertRule;
import ar.gob.santotome.tanksight.network.domain.model.ScheduledCut;
import ar.gob.santotome.tanksight.network.domain.model.SupplySource;
import ar.gob.santotome.tanksight.network.domain.model.Tank;
import ar.gob.santotome.tanksight.network.domain.model.Zone;
import java.util.List;
import java.util.UUID;

public interface NetworkCatalogUseCase {

  PagedView<SupplySource> listSupplySources(int page, int size);

  SupplySource createSupplySource(CreateSupplySourceCommand command);

  SupplySource updateSupplySource(UpdateSupplySourceCommand command);

  PagedView<Tank> listTanks(int page, int size);

  Tank getTank(UUID tankId);

  List<Tank> listAllActiveTanks();

  Tank createTank(CreateTankCommand command);

  Tank updateTank(UpdateTankCommand command);

  PagedView<Zone> listZones(int page, int size);

  List<Zone> listAllActiveZones();

  Zone createZone(CreateZoneCommand command);

  Zone updateZone(UpdateZoneCommand command);

  PagedView<AlertRule> listAlertRules(int page, int size);

  List<AlertRule> listAllEnabledAlertRules();

  AlertRule createAlertRule(CreateAlertRuleCommand command);

  AlertRule updateAlertRule(UpdateAlertRuleCommand command);

  PagedView<PublicScheduledCutView> listPublicScheduledCuts(
      int page, int size, boolean activeOnly);

  PagedView<ScheduledCut> listScheduledCuts(int page, int size, boolean activeOnly);

  List<ScheduledCut> listAllActiveScheduledCuts();

  ScheduledCut createScheduledCut(CreateScheduledCutCommand command);

  ScheduledCut updateScheduledCut(UpdateScheduledCutCommand command);

  void cancelScheduledCut(UUID cutId, String correlationId);
}
