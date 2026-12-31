package ar.gob.santotome.tanksight.telemetry.infrastructure.in.messaging;

import ar.gob.santotome.tanksight.telemetry.domain.port.TankConfigPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NetworkChangedListener {

  private static final Logger log = LoggerFactory.getLogger(NetworkChangedListener.class);

  private final TankConfigPort tankConfigPort;

  public NetworkChangedListener(TankConfigPort tankConfigPort) {
    this.tankConfigPort = tankConfigPort;
  }

  @KafkaListener(topics = "${tanksight.telemetry.network-changed-topic}")
  public void onNetworkChanged(String payload) {
    tankConfigPort.invalidateCache();
    log.debug("Invalidated tank config cache after network.changed.v1 event");
  }
}
