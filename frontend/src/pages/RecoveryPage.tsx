import { useState, type FormEvent } from 'react';
import { useMutation } from '@tanstack/react-query';
import { AlertCircle, Check, CheckCircle2 } from 'lucide-react';
import { Link, Navigate } from 'react-router-dom';
import { apiFetch } from '../api/client';
import { describeApiError } from '../api/errors';
import { useAuth } from '../auth/AuthContext';
import { FieldError, focusFirstInvalid } from '../components/FieldError';
import { Spinner } from '../components/Loading';
import { messages } from '../i18n/es-AR';
import { redirectPathForUser } from '../utils/authValidation';

export function RecoveryPage() {
  const { user, loading } = useAuth();
  const [identifier, setIdentifier] = useState('');
  const [touched, setTouched] = useState(false);
  const [feedback, setFeedback] = useState<{ kind: 'success' | 'error'; text: string } | null>(
    null
  );

  const error =
    identifier.trim().length < 3
      ? 'Ingresá tu correo electrónico o DNI para continuar.'
      : undefined;

  const recoveryMutation = useMutation({
    mutationFn: () =>
      apiFetch<{ status: string }>('/api/v1/auth/recovery', {
        method: 'POST',
        body: JSON.stringify({ identifier: identifier.trim() })
      }),
    onSuccess: () => {
      setFeedback({ kind: 'success', text: messages.auth.recoverySuccess });
      setIdentifier('');
      setTouched(false);
    },
    onError: (err) => {
      setFeedback({
        kind: 'error',
        text: describeApiError(err, 'No pudimos procesar la solicitud. Intentá nuevamente.')
      });
    }
  });

  if (!loading && user) {
    return <Navigate to={redirectPathForUser(user)} replace />;
  }

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    setTouched(true);
    if (error) {
      focusFirstInvalid({ identifier: error }, [{ key: 'identifier', id: 'recovery-identifier' }]);
      return;
    }
    setFeedback(null);
    recoveryMutation.mutate();
  };

  return (
    <main id="main-content" tabIndex={-1} className="auth-shell">
      <section className="auth-split">
        <aside className="auth-brand-panel is-centered">
          <div className="auth-brand-inner">
            <h2>Volvé a tu cuenta</h2>
            <p className="auth-brand-lead">
              Ingresá tu correo o DNI. Protegemos tus datos y mostramos siempre una respuesta
              general para evitar consultas de terceros.
            </p>
            <figure className="auth-photo-frame">
              <img
                className="auth-photo"
                src="/images/auth-recovery-glass.webp"
                alt="Vaso de vidrio con agua potable clara iluminado por luz natural"
                width={960}
                height={640}
              />
            </figure>
            <ul className="auth-visual-list">
              <li>
                <Check size={16} aria-hidden="true" />
                <span>Protegemos tu identidad frente a consultas de terceros.</span>
              </li>
              <li>
                <Check size={16} aria-hidden="true" />
                <span>Conservás el historial de tus reclamos y avisos del sector.</span>
              </li>
            </ul>
          </div>
        </aside>

        <section className="auth-form-panel">
          <div className="auth-form-inner">
            <div className="auth-card-head">
              <h1>{messages.auth.recoveryTitle}</h1>
              <p className="muted">{messages.auth.recoverySubtitle}</p>
            </div>

            {feedback && (
              <div
                className={`banner ${feedback.kind === 'error' ? 'banner-error' : 'banner-success'}`}
                role={feedback.kind === 'error' ? 'alert' : 'status'}
              >
                {feedback.kind === 'error' ? (
                  <AlertCircle size={16} aria-hidden="true" />
                ) : (
                  <CheckCircle2 size={16} aria-hidden="true" />
                )}
                <span>{feedback.text}</span>
              </div>
            )}

            <form className="form-grid" onSubmit={handleSubmit} noValidate>
              <div className="field field-full">
                <label htmlFor="recovery-identifier">{messages.auth.identifier}</label>
                <input
                  id="recovery-identifier"
                  className="input"
                  autoComplete="username"
                  value={identifier}
                  onChange={(e) => setIdentifier(e.target.value)}
                  onBlur={() => setTouched(true)}
                  aria-invalid={Boolean(touched && error)}
                  aria-describedby={touched && error ? 'recovery-identifier-error' : undefined}
                />
                <FieldError id="recovery-identifier-error" message={touched ? error : undefined} />
              </div>

              <div className="field-full auth-submit-row">
                <button
                  type="submit"
                  className="btn btn-primary btn-block"
                  disabled={recoveryMutation.isPending}
                >
                  {recoveryMutation.isPending && <Spinner />}
                  <span>{messages.auth.recoveryBtn}</span>
                </button>
              </div>
            </form>

            <p className="auth-switch">
              <span>¿Recordaste tu contraseña? </span>
              <Link to="/access">Iniciar sesión</Link>
            </p>
          </div>
        </section>
      </section>
    </main>
  );
}
