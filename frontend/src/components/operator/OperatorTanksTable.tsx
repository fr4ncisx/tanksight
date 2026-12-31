import { messages } from '../../i18n/es-AR';
import type { TankSnapshot } from '../../types/network';
import { SkeletonBlock } from '../Loading';

interface OperatorTanksTableProps {
  tanks: TankSnapshot[];
  isLoading: boolean;
  selectedTankId: string | null;
  onHoverTank: (id: string) => void;
  onToggleTank: (id: string) => void;
}

export function OperatorTanksTable({
  tanks,
  isLoading,
  selectedTankId,
  onHoverTank,
  onToggleTank
}: OperatorTanksTableProps) {
  return (
    <section className="card">
      <h2>{messages.operator.tanksTitle}</h2>
      {isLoading ? (
        <SkeletonBlock height={180} />
      ) : (
        <div className="table-scroll">
          <table className="responsive-table">
            <thead>
              <tr>
                <th>Código</th>
                <th>Nombre</th>
                <th>Nivel</th>
                <th>Volumen</th>
                <th>Ingreso / Salida</th>
                <th>ETA</th>
                <th>Dato</th>
              </tr>
            </thead>
            <tbody>
              {tanks.map((t) => (
                <tr
                  key={t.id}
                  className={`tank-row${selectedTankId === t.id ? ' selected' : ''}`}
                  onMouseEnter={() => onHoverTank(t.id)}
                  onClick={() => onToggleTank(t.id)}
                >
                  <td className="mono" data-label="Código">
                    {t.code}
                  </td>
                  <td data-label="Nombre">{t.name}</td>
                  <td className="mono" data-label="Nivel">
                    {t.levelPct}%
                  </td>
                  <td className="mono" data-label="Volumen">
                    {t.volumeM3} / {t.maxCapacityM3} m³
                  </td>
                  <td className="mono" data-label="Ingreso / Salida">
                    {t.inflowM3h} / {t.outflowM3h} m³/h
                  </td>
                  <td className="mono" data-label="ETA">
                    {t.etaMinutes === null
                      ? messages.operator.infiniteEta
                      : `${t.etaMinutes} ${messages.operator.etaUnit}`}
                  </td>
                  <td data-label="Dato">
                    {t.dataConfidence === 'VERIFIED'
                      ? messages.operator.confidenceVerified
                      : messages.operator.confidenceEstimated}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
