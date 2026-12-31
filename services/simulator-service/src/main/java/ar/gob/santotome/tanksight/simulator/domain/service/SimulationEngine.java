package ar.gob.santotome.tanksight.simulator.domain.service;

import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedReading;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatedTankConfig;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulationScenario;
import ar.gob.santotome.tanksight.simulator.domain.model.SimulatorState;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class SimulationEngine {

  private final Map<UUID, Double> currentHeights = new ConcurrentHashMap<>();
  private final AtomicLong tickCounter = new AtomicLong(0);
  private final long tickMs;
  private volatile SimulationScenario activeScenario = SimulationScenario.NORMAL;
  private volatile String targetTankCode;
  private volatile Instant lastTickAt;

  public SimulationEngine(long tickMs) {
    this.tickMs = tickMs;
  }

  public synchronized SimulatorState setScenario(
      SimulationScenario scenario, String targetTankCode) {
    this.activeScenario = scenario != null ? scenario : SimulationScenario.NORMAL;
    this.targetTankCode =
        (targetTankCode == null || targetTankCode.isBlank())
            ? null
            : targetTankCode.trim().toUpperCase();
    return currentState();
  }

  public SimulatorState currentState() {
    return new SimulatorState(
        activeScenario, targetTankCode, tickMs, tickCounter.get(), lastTickAt);
  }

  public List<SimulatedReading> generateTick(List<SimulatedTankConfig> tanks, Instant now) {
    long tick = tickCounter.incrementAndGet();
    this.lastTickAt = now;
    List<SimulatedReading> readings = new ArrayList<>(tanks.size());
    SimulationScenario scenario = this.activeScenario;
    String target = this.targetTankCode;

    for (SimulatedTankConfig tank : tanks) {
      if (!tank.active()) {
        continue;
      }
      boolean affected = (target == null) || target.equalsIgnoreCase(tank.code());
      SimulationScenario effective = affected ? scenario : SimulationScenario.NORMAL;
      double prevHeight =
          currentHeights.computeIfAbsent(tank.id(), id -> tank.maxHeightMeters() * 0.78);
      double wave = Math.sin((tick + tank.code().hashCode()) * 0.5) * 0.04;

      double inflow;
      double outflow;
      double nextHeight;

      switch (effective) {
        case INFLOW_DROP -> {
          inflow = tank.baselineInflowM3h() * 0.35;
          outflow = tank.baselineOutflowM3h() * 1.05;
          nextHeight = Math.max(tank.maxHeightMeters() * 0.12, prevHeight - tank.maxHeightMeters() * 0.08);
        }
        case TANK_DRAIN -> {
          inflow = tank.baselineInflowM3h() * 0.15;
          outflow = tank.baselineOutflowM3h() * 1.40;
          nextHeight = Math.max(tank.maxHeightMeters() * 0.08, prevHeight - tank.maxHeightMeters() * 0.22);
        }
        case RECOVERY -> {
          inflow = tank.baselineInflowM3h() * 1.30;
          outflow = tank.baselineOutflowM3h() * 0.85;
          nextHeight = Math.min(tank.maxHeightMeters() * 0.82, prevHeight + tank.maxHeightMeters() * 0.18);
        }
        case SCHEDULED_CUT -> {
          inflow = tank.baselineInflowM3h() * 0.20;
          outflow = tank.baselineOutflowM3h() * 0.10;
          nextHeight = prevHeight;
        }
        case NORMAL, COMPLAINT_BURST -> {
          inflow = tank.baselineInflowM3h() * (1.0 + wave);
          outflow = tank.baselineOutflowM3h() * (1.0 - wave * 0.5);
          double targetHeight = tank.maxHeightMeters() * 0.78;
          nextHeight = prevHeight + (targetHeight - prevHeight) * 0.25;
        }
        default -> {
          inflow = tank.baselineInflowM3h();
          outflow = tank.baselineOutflowM3h();
          nextHeight = prevHeight;
        }
      }

      double clampedHeight = Math.max(0.0, Math.min(tank.maxHeightMeters(), nextHeight));
      currentHeights.put(tank.id(), clampedHeight);

      readings.add(
          new SimulatedReading(
              tank.id(),
              tank.code(),
              now,
              round2(Math.max(0.0, inflow)),
              round2(Math.max(0.0, outflow)),
              round2(clampedHeight),
              "simulator:" + effective.name().toLowerCase()));
    }
    return readings;
  }

  private static double round2(double value) {
    return Math.round(value * 100.0) / 100.0;
  }
}
