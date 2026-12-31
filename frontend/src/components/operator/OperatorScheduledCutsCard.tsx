import type { FormEvent } from 'react';
import { messages } from '../../i18n/es-AR';
import type { PublicZone } from '../../types/network';
import { FieldError } from '../FieldError';
import { Spinner } from '../Loading';

interface OperatorScheduledCutsCardProps {
  zones: PublicZone[];
  cutZoneId: string;
  cutStartsAt: string;
  cutEndsAt: string;
  cutReason: string;
  touched: Record<string, boolean>;
  errors: Record<string, string | undefined>;
  isSubmitting: boolean;
  onZoneChange: (value: string) => void;
  onStartsAtChange: (value: string) => void;
  onEndsAtChange: (value: string) => void;
  onReasonChange: (value: string) => void;
  onBlurField: (field: 'cutZoneId' | 'cutStartsAt' | 'cutEndsAt' | 'cutReason') => void;
  onSubmit: (event: FormEvent) => void;
}

export function OperatorScheduledCutsCard({
  zones,
  cutZoneId,
  cutStartsAt,
  cutEndsAt,
  cutReason,
  touched,
  errors,
  isSubmitting,
  onZoneChange,
  onStartsAtChange,
  onEndsAtChange,
  onReasonChange,
  onBlurField,
  onSubmit
}: OperatorScheduledCutsCardProps) {
  return (
    <article className="card">
      <h2>{messages.operator.cutsTitle}</h2>
      <form className="form-grid" onSubmit={onSubmit} noValidate>
        <div className="field field-full">
          <label htmlFor="cut-zone">{messages.operator.zoneLabel}</label>
          <select
            id="cut-zone"
            className="select"
            value={cutZoneId}
            onChange={(e) => onZoneChange(e.target.value)}
            onBlur={() => onBlurField('cutZoneId')}
            aria-invalid={Boolean(touched.cutZoneId && errors.cutZoneId)}
            aria-describedby={touched.cutZoneId && errors.cutZoneId ? 'cut-zone-error' : undefined}
          >
            <option value="">Seleccionar zona...</option>
            {zones.map((z) => (
              <option key={z.id} value={z.id}>
                {z.name}
              </option>
            ))}
          </select>
          <FieldError id="cut-zone-error" message={touched.cutZoneId ? errors.cutZoneId : undefined} />
        </div>
        <div className="field">
          <label htmlFor="cut-start">{messages.operator.startsAtLabel}</label>
          <input
            id="cut-start"
            type="datetime-local"
            className="input mono"
            value={cutStartsAt}
            onChange={(e) => onStartsAtChange(e.target.value)}
            onBlur={() => onBlurField('cutStartsAt')}
            aria-invalid={Boolean(touched.cutStartsAt && errors.cutStartsAt)}
            aria-describedby={
              touched.cutStartsAt && errors.cutStartsAt ? 'cut-start-error' : undefined
            }
          />
          <FieldError
            id="cut-start-error"
            message={touched.cutStartsAt ? errors.cutStartsAt : undefined}
          />
        </div>
        <div className="field">
          <label htmlFor="cut-end">{messages.operator.endsAtLabel}</label>
          <input
            id="cut-end"
            type="datetime-local"
            className="input mono"
            value={cutEndsAt}
            onChange={(e) => onEndsAtChange(e.target.value)}
            onBlur={() => onBlurField('cutEndsAt')}
            aria-invalid={Boolean(touched.cutEndsAt && errors.cutEndsAt)}
            aria-describedby={touched.cutEndsAt && errors.cutEndsAt ? 'cut-end-error' : undefined}
          />
          <FieldError id="cut-end-error" message={touched.cutEndsAt ? errors.cutEndsAt : undefined} />
        </div>
        <div className="field field-full">
          <label htmlFor="cut-reason">{messages.operator.reasonLabel}</label>
          <input
            id="cut-reason"
            className="input"
            value={cutReason}
            onChange={(e) => onReasonChange(e.target.value)}
            onBlur={() => onBlurField('cutReason')}
            aria-invalid={Boolean(touched.cutReason && errors.cutReason)}
            aria-describedby={
              touched.cutReason && errors.cutReason ? 'cut-reason-error' : undefined
            }
          />
          <FieldError
            id="cut-reason-error"
            message={touched.cutReason ? errors.cutReason : undefined}
          />
        </div>
        <div className="field-full">
          <button type="submit" className="btn btn-primary" disabled={isSubmitting}>
            {isSubmitting && <Spinner />}
            <span>{messages.operator.createCut}</span>
          </button>
        </div>
      </form>
    </article>
  );
}
