package ar.gob.santotome.tanksight.network.domain.port;

import ar.gob.santotome.tanksight.network.domain.model.AlertRule;
import ar.gob.santotome.tanksight.network.domain.model.AlertRuleType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AlertRuleRepositoryPort {

  AlertRule save(AlertRule rule);

  AlertRule update(AlertRule rule);

  Optional<AlertRule> findById(UUID id);

  Optional<AlertRule> findByTypeAndTank(AlertRuleType ruleType, UUID tankId);

  List<AlertRule> findPage(int offset, int limit);

  List<AlertRule> findAllEnabled();

  long count();
}
