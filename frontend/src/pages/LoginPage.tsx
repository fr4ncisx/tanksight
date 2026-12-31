import { useState, type FormEvent } from 'react';
import { useMutation } from '@tanstack/react-query';
import { AlertCircle, Check, CheckCircle2 } from 'lucide-react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { apiFetch } from '../api/client';
import { describeApiError } from '../api/errors';
import { useAuth } from '../auth/AuthContext';
import { PasswordInput } from '../components/auth/PasswordInput';
import { FieldError, focusFirstInvalid } from '../components/FieldError';
import { Spinner } from '../components/Loading';
import { messages } from '../i18n/es-AR';
import type { UserSummary } from '../types/identity';
import { LOGIN_FIELD_ORDER } from '../utils/authConstants';
import { redirectPathForUser } from '../utils/authValidation';

export function LoginPage() {
  const { user, loading, refreshUser } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const routeState = (location.state as { notice?: string; prefillEmail?: string } | null) ?? null;

  const [identifier, setIdentifier] = useState(routeState?.prefillEmail ?? '');
  const [password, setPassword] = useState('');
  const [touched, setTouched] = useState<Record<string, boolean>>({});
  const [feedback, setFeedback] = useState<{ kind: 'success' | 'error'; text: string } | null>(
    routeState?.notice ? { kind: 'success', text: routeState.notice } : null
  );

  const errors: Record<string, string | undefined> = {
    identifier:
      identifier.trim().length === 0
        ? 'Ingresá tu correo electrónico o DNI para continuar.'
        : undefined,
    password: password.length === 0 ? 'Ingresá tu contraseña para iniciar sesión.' : undefined
  };

  const loginMutation = useMutation({
    mutationFn: () =>
      apiFetch<UserSummary>('/api/v1/auth/login', {
        method: 'POST',
        body: JSON.stringify({ identifier: identifier.trim(), password })
      }),
    onSuccess: async (signedIn) => {
      setFeedback(null);
      await refreshUser(true);
      navigate(redirectPathForUser(signedIn), { replace: true });
    },
    onError: (err) => {
      setFeedback({
        kind: 'error',
        text: describeApiError(err, 'No se pudo iniciar sesión.')
      });
    }
  });

  if (!loading && user) {
    return <Navigate to={redirectPathForUser(user)} replace />;
  }

  const markTouched = (key: string) => {
    setTouched((prev) => (prev[key] ? prev : { ...prev, [key]: true }));
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    setTouched({ identifier: true, password: true });
    if (errors.identifier || errors.password) {
      focusFirstInvalid(errors, LOGIN_FIELD_ORDER);
      return;
    }
    setFeedback(null);
    loginMutation.mutate();
  };

  return (
    <main id="main-content" tabIndex={-1} className="auth-shell">
      <section className="auth-split">
        <aside className="auth-brand-panel is-centered">
          <div className="auth-brand-inner">
            <h2>Tu servicio en un lugar</h2>
            <p className="auth-brand-lead">
              Consultá el estado de tu sector, los cortes previstos y el avance de tus reclamos en
              un solo panel.
            </p>
            <figure className="auth-photo-frame">
              <img
                className="auth-photo"
                src="/images/auth-access-tap.webp"
                alt="Agua potable saliendo de una canilla hacia un vaso de vidrio"
                width={960}
                height={640}
              />
            </figure>
            <ul className="auth-visual-list">
              <li>
                <Check size={16} aria-hidden="true" />
                <span>Revisá el estado del suministro en tu domicilio.</span>
              </li>
              <li>
                <Check size={16} aria-hidden="true" />
                <span>Recibí avisos de cortes programados y novedades del sector.</span>
              </li>
              <li>
                <Check size={16} aria-hidden="true" />
                <span>Registrá y seguí cada reclamo hasta su cierre.</span>
              </li>
            </ul>
          </div>
        </aside>

        <section className="auth-form-panel">
          <div className="auth-form-inner">
            <div className="auth-card-head">
              <h1>{messages.auth.loginTitle}</h1>
              <p className="muted">{messages.auth.loginSubtitle}</p>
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
                <label htmlFor="login-identifier">{messages.auth.identifier}</label>
                <input
                  id="login-identifier"
                  className="input"
                  autoComplete="username"
                  value={identifier}
                  onChange={(e) => setIdentifier(e.target.value)}
                  onBlur={() => markTouched('identifier')}
                  aria-invalid={Boolean(touched.identifier && errors.identifier)}
                  aria-describedby={
                    touched.identifier && errors.identifier ? 'login-identifier-error' : undefined
                  }
                />
                <FieldError
                  id="login-identifier-error"
                  message={touched.identifier ? errors.identifier : undefined}
                />
              </div>

              <div className="field field-full">
                <label htmlFor="login-password">{messages.auth.password}</label>
                <PasswordInput
                  id="login-password"
                  value={password}
                  onChange={setPassword}
                  onBlur={() => markTouched('password')}
                  autoComplete="current-password"
                  ariaInvalid={Boolean(touched.password && errors.password)}
                  ariaDescribedBy={
                    touched.password && errors.password ? 'login-password-error' : undefined
                  }
                />
                <FieldError
                  id="login-password-error"
                  message={touched.password ? errors.password : undefined}
                />
                <div className="auth-inline-link-row">
                  <Link to="/recovery" className="auth-inline-link">
                    ¿Olvidaste tu contraseña?
                  </Link>
                </div>
              </div>

              <div className="field-full auth-submit-row">
                <button
                  type="submit"
                  className="btn btn-primary btn-block"
                  disabled={loginMutation.isPending}
                >
                  {loginMutation.isPending && <Spinner />}
                  <span>{messages.auth.submitLogin}</span>
                </button>
              </div>
            </form>

            <p className="auth-switch">
              <span>¿Todavía no tenés cuenta? </span>
              <Link to="/register">Crear cuenta</Link>
            </p>
          </div>
        </section>
      </section>
    </main>
  );
}
