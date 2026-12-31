import type { FormEvent } from 'react';
import { SkeletonBlock, Spinner } from '../Loading';
import { messages } from '../../i18n/es-AR';
import type { PublicTank } from '../../types/network';
import type { SimulatorState } from '../../types/telemetry';
import { SCENARIO_OPTIONS, scenarioLabel } from './adminLabels';

interface SimulatorPanelProps {
  simLoading: boolean;
  simState: SimulatorState | undefined;
  scenario: string;
  targetTankCode: string;
  tankOptions: PublicTank[];
  isApplying: boolean;
  isTicking: boolean;
  onScenarioChange: (value: string) => void;
  onTargetTankChange: (value: string) => void;
  onSubmit: (event: FormEvent) => void;
  onRunTick: () => void;
}

export function SimulatorPanel({
  simLoading,
  simState,
  scenario,
  targetTankCode,
  tankOptions,
  isApplying,
  isTicking,
  onScenarioChange,
  onTargetTankChange,
  onSubmit,
  onRunTick
}: SimulatorPanelProps) {
  return (
    <article className="card">
      <h2>{messages.admin.simulatorTitle}</h2>
      {simLoading ? (
        <SkeletonBlock height={18} width="65%" />
      ) : (
        simState && (
          <p className="muted" style={{ margin: 0 }}>
            Activo: <strong>{scenarioLabel(simState.scenario)}</strong>
            {simState.targetTankCode ? ` (${simState.targetTankCode})` : ''} ·{' '}
            <span className="mono">
              {simState.totalTicksExecuted} lecturas · cada {Math.round(simState.tickMs / 1000)} s
            </span>
          </p>
        )
      )}
      <form className="form-grid" onSubmit={onSubmit} noValidate>
        <div className="field">
          <label htmlFor="sim-scenario">{messages.admin.scenarioLabel}</label>
          <select
            id="sim-scenario"
            className="select"
            value={scenario}
            onChange={(e) => onScenarioChange(e.target.value)}
          >
            {SCENARIO_OPTIONS.map((code) => (
              <option key={code} value={code}>
                {scenarioLabel(code)}
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label htmlFor="sim-target">{messages.admin.targetTankLabel}</label>
          <select
            id="sim-target"
            className="select"
            value={targetTankCode}
            onChange={(e) => onTargetTankChange(e.target.value)}
          >
            <option value="">{messages.admin.allTanksOption}</option>
            {tankOptions.map((tank) => (
              <option key={tank.id} value={tank.code}>
                {tank.code} — {tank.name}
              </option>
            ))}
          </select>
        </div>
        <div className="field-full row-actions">
          <button type="submit" className="btn btn-primary" disabled={isApplying}>
            {isApplying && <Spinner />}
            <span>{messages.admin.applyScenario}</span>
          </button>
          <button
            type="button"
            className="btn btn-secondary"
            disabled={isTicking}
            onClick={onRunTick}
          >
            {isTicking && <Spinner />}
            <span>{messages.admin.runTick}</span>
          </button>
        </div>
      </form>
      <p className="muted" style={{ fontSize: 13 }}>
        {messages.admin.simulatorNote}
      </p>
    </article>
  );
}
