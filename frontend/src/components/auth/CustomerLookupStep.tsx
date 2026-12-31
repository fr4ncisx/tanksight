import { useRef, type FormEvent, type RefObject } from 'react';
import { AlertCircle } from 'lucide-react';
import { Link } from 'react-router-dom';
import { messages } from '../../i18n/es-AR';
import { FieldError } from '../FieldError';
import { Spinner } from '../Loading';
import { RequiredMark } from './RequiredMark';

interface CustomerLookupStepProps {
  stageAnimClass: string;
  lookupInputRef: RefObject<HTMLInputElement | null>;
  customerNumber: string;
  normalizedCustomer: string;
  customerDigitsOnly: boolean;
  lookupLoading: boolean;
  customerAlreadyRegistered: boolean;
  customerNotFound: boolean;
  lookupError: string | null;
  customerError: string | undefined;
  customerTouched: boolean;
  onCustomerChange: (value: string) => void;
  onCustomerBlur: () => void;
  onSubmit: (event: FormEvent) => void;
  onOpenProvisional: () => void;
}

export function CustomerLookupStep({
  stageAnimClass,
  lookupInputRef,
  customerNumber,
  normalizedCustomer,
  customerDigitsOnly,
  lookupLoading,
  customerAlreadyRegistered,
  customerNotFound,
  lookupError,
  customerError,
  customerTouched,
  onCustomerChange,
  onCustomerBlur,
  onSubmit,
  onOpenProvisional
}: CustomerLookupStepProps) {
  const invoiceDialogRef = useRef<HTMLDialogElement | null>(null);

  return (
    <div key="lookup" className={`auth-form-inner ${stageAnimClass}`}>
      <div className="auth-card-head">
        <h1>{messages.auth.registerTitle}</h1>
        <p className="muted">{messages.auth.registerLookupSubtitle}</p>
        <p className="field-hint">{messages.auth.requiredLegend}</p>
      </div>

      <form className="auth-form-stack" onSubmit={onSubmit} noValidate>
        <div className="field field-full">
          <label htmlFor="verify-customer">
            {messages.auth.customerNumber}
            <RequiredMark />
          </label>
          <div className="lookup-input-row">
            <div className="input-with-spinner">
              <input
                ref={lookupInputRef}
                id="verify-customer"
                className="input mono"
                inputMode="numeric"
                value={customerNumber}
                onChange={(e) => onCustomerChange(e.target.value)}
                onBlur={onCustomerBlur}
                aria-invalid={Boolean(
                  (customerTouched && customerError) || customerNotFound || lookupError
                )}
                aria-describedby="verify-customer-status"
              />
              {lookupLoading && (
                <span className="input-spinner-slot" aria-hidden="true">
                  <Spinner />
                </span>
              )}
            </div>
            <button
              type="submit"
              className="btn btn-primary"
              disabled={lookupLoading || normalizedCustomer.length < 4 || !customerDigitsOnly}
            >
              {messages.auth.customerLookupBtn}
            </button>
          </div>
          <div id="verify-customer-status">
            {lookupLoading ? (
              <span className="lookup-status" role="status">
                {messages.auth.customerLookupSearching}
              </span>
            ) : customerAlreadyRegistered ? (
              <div className="lookup-notice" role="alert">
                <span className="lookup-notice-head">
                  <AlertCircle size={16} aria-hidden="true" />
                  <span>{messages.auth.customerAlreadyRegistered}</span>
                </span>
                <div className="lookup-notice-links">
                  <Link to="/recovery">Recuperar tu cuenta</Link>
                  <Link to="/access">Iniciar sesión</Link>
                </div>
              </div>
            ) : lookupError ? (
              <FieldError id="verify-customer-lookup-error" message={lookupError} />
            ) : customerTouched || customerNotFound ? (
              <FieldError id="verify-customer-error" message={customerError} />
            ) : (
              <span className="field-hint">{messages.auth.customerLookupHint}</span>
            )}
          </div>
          {!customerAlreadyRegistered && (
            <div className="auth-mode-row">
              <button type="button" className="auth-mode-toggle" onClick={onOpenProvisional}>
                {messages.auth.noCustomerToggle}
              </button>
            </div>
          )}
          {!customerAlreadyRegistered && (
            <>
              <figure className="invoice-guide">
                <button
                  type="button"
                  className="invoice-zoom-btn"
                  onClick={() => invoiceDialogRef.current?.showModal()}
                  aria-label={messages.auth.invoiceZoomHint}
                >
                  <img
                    src="/images/customer-number-invoice.webp"
                    alt="Factura de agua de ejemplo con el número de cliente resaltado en un recuadro rojo"
                    width={1200}
                    height={840}
                    loading="lazy"
                  />
                  <span className="invoice-zoom-caption">{messages.auth.invoiceZoomHint}</span>
                </button>
              </figure>
              <dialog
                ref={invoiceDialogRef}
                className="invoice-dialog"
                aria-label="Factura ampliada"
                onClick={(e) => {
                  if (e.target === e.currentTarget) {
                    invoiceDialogRef.current?.close();
                  }
                }}
              >
                <div className="invoice-dialog-head">
                  <strong>Número de cliente resaltado en rojo</strong>
                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={() => invoiceDialogRef.current?.close()}
                  >
                    {messages.auth.invoiceCloseLabel}
                  </button>
                </div>
                <img
                  src="/images/customer-number-invoice.webp"
                  alt="Factura de agua ampliada con el número de cliente resaltado en rojo"
                  width={1200}
                  height={840}
                />
              </dialog>
            </>
          )}
        </div>
      </form>

      <p className="auth-switch">
        <span>¿Ya tenés cuenta? </span>
        <Link to="/login">Iniciar sesión</Link>
      </p>
    </div>
  );
}
