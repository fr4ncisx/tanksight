package ar.gob.santotome.tanksight.simulator.domain.port;

import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedReading;

public interface TelemetryClientPort {

  void sendReading(SimulatedReading reading, String correlationId);
}
