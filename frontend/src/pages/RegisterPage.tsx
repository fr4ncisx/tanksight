import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Check } from 'lucide-react';
import { Navigate, useNavigate } from 'react-router-dom';
import { ApiError, apiFetch } from '../api/client';
import { describeApiError } from '../api/errors';
import { useAuth } from '../auth/AuthContext';
import { CustomerLookupStep } from '../components/auth/CustomerLookupStep';
import { RegisterDetailsForm } from '../components/auth/RegisterDetailsForm';
import { focusFirstInvalid } from '../components/FieldError';
import { messages } from '../i18n/es-AR';
import type {
  ConnectionType,
  ContactChannel,
  CustomerLookupResponse,
  SupplyRelationship,
  UserSummary
} from '../types/identity';
import type { PublicOverview } from '../types/network';
import {
  EMAIL_PATTERN,
  LOOKUP_AUTO_MIN_DIGITS,
  LOOKUP_DEBOUNCE_MS,
  REGISTER_FIELD_ORDER
} from '../utils/authConstants';
import {
  evaluatePassword,
  parseBirthParts,
  phoneDigitCount,
  redirectPathForUser
} from '../utils/authValidation';

export function RegisterPage() {
  const { user, loading } = useAuth();
  const navigate = useNavigate();

  const [stage, setStage] = useState<'lookup' | 'details'>('lookup');
  const [stageDirection, setStageDirection] = useState<'none' | 'forward' | 'backward'>('none');
  const [provisionalMode, setProvisionalMode] = useState(false);
  const [customerNumber, setCustomerNumber] = useState('');
  const [lookupResult, setLookupResult] = useState<CustomerLookupResponse | null>(null);
  const [lookupLoading, setLookupLoading] = useState(false);
  const [lookupError, setLookupError] = useState<string | null>(null);
  const [submitAttempted, setSubmitAttempted] = useState(false);
  const lastLookedUpRef = useRef('');
  const detailsHeadingRef = useRef<HTMLHeadingElement | null>(null);
  const lookupInputRef = useRef<HTMLInputElement | null>(null);
  const hasMountedStageRef = useRef(false);

  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [dni, setDni] = useState('');
  const [birthDay, setBirthDay] = useState('');
  const [birthMonth, setBirthMonth] = useState('');
  const [birthYear, setBirthYear] = useState('');
  const [regEmail, setRegEmail] = useState('');
  const [regEmailConfirm, setRegEmailConfirm] = useState('');
  const [phone, setPhone] = useState('');
  const [contactChannel, setContactChannel] = useState<ContactChannel>('EMAIL');
  const [streetName, setStreetName] = useState('');
  const [streetNumber, setStreetNumber] = useState('');
  const [apartment, setApartment] = useState('');
  const [sectorCode, setSectorCode] = useState<string>('');
  const [mapPickFeedback, setMapPickFeedback] = useState<{
    kind: 'picked' | 'outside';
    text: string;
  } | null>(null);
  const [supplyRelationship, setSupplyRelationship] = useState<SupplyRelationship>('OWNER');
  const [connectionType, setConnectionType] = useState<ConnectionType>('RESIDENTIAL');

  const zonesQuery = useQuery({
    queryKey: ['public-overview-zones'],
    enabled: provisionalMode,
    staleTime: 60_000,
    queryFn: () => apiFetch<PublicOverview>('/api/v1/public/overview')
  });
  const pickerZones = useMemo(
    () => (Array.isArray(zonesQuery.data?.zones) ? zonesQuery.data.zones : []),
    [zonesQuery.data]
  );

  const [verificationToken, setVerificationToken] = useState<string | null>(null);
  const [regPassword, setRegPassword] = useState('');
  const [regPasswordConfirm, setRegPasswordConfirm] = useState('');
  const [termsAccepted, setTermsAccepted] = useState(false);
  const [truthDeclared, setTruthDeclared] = useState(false);
  const [alertsOptIn, setAlertsOptIn] = useState(false);
  const [touched, setTouched] = useState<Record<string, boolean>>({});
  const [feedback, setFeedback] = useState<{ kind: 'success' | 'error'; text: string } | null>(
    null
  );

  const normalizedCustomer = customerNumber.trim().replace(/\s+/g, '');
  const customerDigitsOnly = /^[0-9]+$/.test(normalizedCustomer);
  const customerAvailable = !provisionalMode && lookupResult?.status === 'AVAILABLE';
  const customerAlreadyRegistered =
    !provisionalMode && lookupResult?.status === 'ALREADY_REGISTERED';
  const customerNotFound = !provisionalMode && lookupResult?.status === 'NOT_FOUND';
  const fieldsUnlocked = provisionalMode || customerAvailable;

  const runLookup = useCallback(
    async (code: string) => {
      if (provisionalMode) {
        return;
      }
      const clean = code.trim().replace(/\s+/g, '');
      if (clean.length < 4 || !/^[0-9]+$/.test(clean) || clean === lastLookedUpRef.current) {
        return;
      }
      lastLookedUpRef.current = clean;
      setLookupLoading(true);
      setLookupError(null);
      setVerificationToken(null);
      try {
        const res = await apiFetch<CustomerLookupResponse>('/api/v1/auth/customers/lookup', {
          method: 'POST',
          body: JSON.stringify({ customerNumber: clean })
        });
        if (lastLookedUpRef.current === clean) {
          setLookupResult(res);
          if (res.status === 'AVAILABLE') {
            setProvisionalMode(false);
            setSubmitAttempted(false);
            setFeedback(null);
            setTouched({});
            setStageDirection('forward');
            setStage('details');
          }
        }
      } catch (err) {
        if (lastLookedUpRef.current === clean) {
          setLookupResult(null);
          setLookupError(
            describeApiError(err, 'No pudimos consultar el número de cliente. Intentá nuevamente.')
          );
        }
      } finally {
        if (lastLookedUpRef.current === clean) {
          setLookupLoading(false);
        }
      }
    },
    [provisionalMode]
  );

  useEffect(() => {
    if (!hasMountedStageRef.current) {
      hasMountedStageRef.current = true;
      return;
    }
    const reduced =
      typeof window !== 'undefined' &&
      typeof window.matchMedia === 'function' &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (typeof window !== 'undefined' && typeof window.scrollTo === 'function') {
      window.scrollTo({ top: 0, behavior: reduced ? 'auto' : 'smooth' });
    }
    if (stage === 'details') {
      detailsHeadingRef.current?.focus({ preventScroll: true });
    } else {
      lookupInputRef.current?.focus({ preventScroll: true });
    }
  }, [stage]);

  useEffect(() => {
    if (stage !== 'lookup') {
      return;
    }
    if (provisionalMode || !customerDigitsOnly || normalizedCustomer.length < 4) {
      lastLookedUpRef.current = '';
      setLookupResult(null);
      setLookupError(null);
      setLookupLoading(false);
      return;
    }
    if (normalizedCustomer.length < LOOKUP_AUTO_MIN_DIGITS) {
      return;
    }
    const timer = setTimeout(() => {
      void runLookup(normalizedCustomer);
    }, LOOKUP_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [stage, normalizedCustomer, customerDigitsOnly, provisionalMode, runLookup]);

  const pwdState = useMemo(() => evaluatePassword(regPassword), [regPassword]);
  const normalizedEmail = regEmail.trim().toLowerCase();
  const normalizedEmailConfirm = regEmailConfirm.trim().toLowerCase();
  const dniDigits = dni.replace(/\D/g, '');
  const fullName = `${firstName.trim()} ${lastName.trim()}`.trim();
  const phoneDigits = phoneDigitCount(phone);
  const birthState = parseBirthParts(birthDay, birthMonth, birthYear);
  const birthDate = birthState.iso ?? '';

  const errors: Record<string, string | undefined> = {
    customerNumber: provisionalMode
      ? undefined
      : normalizedCustomer.length === 0
        ? 'Ingresá tu número de cliente.'
        : !customerDigitsOnly
          ? 'El número de cliente debe contener solo números.'
          : normalizedCustomer.length < 4
            ? 'El número de cliente debe tener al menos 4 números.'
            : customerNotFound
              ? messages.auth.customerLookupNotFound
              : undefined,
    firstName: provisionalMode
      ? firstName.trim().length === 0
        ? 'Ingresá tu nombre.'
        : firstName.trim().length < 2
          ? 'El nombre debe tener al menos 2 letras.'
          : undefined
      : undefined,
    lastName: provisionalMode
      ? lastName.trim().length === 0
        ? 'Ingresá tu apellido.'
        : lastName.trim().length < 2
          ? 'El apellido debe tener al menos 2 letras.'
          : undefined
      : undefined,
    dni: provisionalMode
      ? dniDigits.length === 0
        ? 'Ingresá tu DNI sin puntos ni espacios.'
        : dniDigits.length < 7 || dniDigits.length > 8
          ? 'El DNI debe tener entre 7 y 8 números.'
          : undefined
      : undefined,
    birthDate: birthState.error,
    email:
      normalizedEmail.length === 0
        ? 'Ingresá tu correo electrónico.'
        : !EMAIL_PATTERN.test(normalizedEmail)
          ? 'Revisá el formato del correo electrónico.'
          : undefined,
    emailConfirm:
      normalizedEmailConfirm.length === 0
        ? 'Volvé a escribir tu correo para confirmarlo.'
        : normalizedEmail !== normalizedEmailConfirm
          ? 'Los correos no coinciden. Revisalos.'
          : undefined,
    phone:
      phoneDigits === 0
        ? 'Ingresá tu número de celular.'
        : phoneDigits < 8 || phoneDigits > 15
          ? 'Ingresá un celular válido de entre 8 y 15 dígitos.'
          : undefined,
    streetName: provisionalMode
      ? streetName.trim().length === 0
        ? 'Ingresá el nombre de tu calle.'
        : streetName.trim().length < 2
          ? 'La calle debe tener al menos 2 caracteres.'
          : undefined
      : undefined,
    streetNumber: provisionalMode
      ? streetNumber.trim().length === 0
        ? 'Ingresá la altura de tu domicilio.'
        : undefined
      : undefined,
    sectorCode: provisionalMode
      ? sectorCode.trim().length === 0
        ? messages.auth.sectorRequiredError
        : undefined
      : undefined,
    password:
      regPassword.length === 0
        ? 'Creá una contraseña segura.'
        : !pwdState.allMet
          ? 'La contraseña todavía no cumple todos los requisitos.'
          : undefined,
    passwordConfirm:
      regPasswordConfirm.length === 0
        ? 'Repetí tu contraseña para confirmarla.'
        : regPassword !== regPasswordConfirm
          ? 'Las contraseñas no coinciden.'
          : undefined,
    termsAccepted: !termsAccepted
      ? 'Necesitás aceptar las Condiciones de uso y la Política de privacidad.'
      : undefined,
    truthDeclared: !truthDeclared ? 'Confirmá que los datos ingresados son correctos.' : undefined
  };

  const isFormValid = fieldsUnlocked && Object.values(errors).every((msg) => !msg);

  const markTouched = (key: string) => {
    setTouched((prev) => (prev[key] ? prev : { ...prev, [key]: true }));
  };

  const markAllTouched = () => {
    const next: Record<string, boolean> = {};
    for (const item of REGISTER_FIELD_ORDER) {
      next[item.key] = true;
    }
    setTouched(next);
  };

  const submitMutation = useMutation({
    mutationFn: async () => {
      let token = verificationToken;
      if (!token) {
        const verified = await apiFetch<{ verificationToken: string }>(
          '/api/v1/auth/identity/verify',
          {
            method: 'POST',
            body: JSON.stringify(
              provisionalMode
                ? {
                    dni: dniDigits,
                    fullName,
                    birthDate,
                    provisional: true
                  }
                : {
                    birthDate,
                    customerNumber: normalizedCustomer
                  }
            )
          }
        );
        token = verified.verificationToken;
        setVerificationToken(token);
      }

      return apiFetch<UserSummary>('/api/v1/auth/register', {
        method: 'POST',
        body: JSON.stringify(
          provisionalMode
            ? {
                verificationToken: token,
                email: normalizedEmail,
                password: regPassword,
                firstName: firstName.trim(),
                lastName: lastName.trim(),
                phone: phone.trim(),
                preferredContactChannel: contactChannel,
                streetName: streetName.trim(),
                streetNumber: streetNumber.trim(),
                apartment: apartment.trim() || null,
                sectorCode,
                supplyRelationship,
                connectionType,
                termsAccepted,
                truthDeclared,
                alertsOptIn,
                useVerifiedProfile: false
              }
            : {
                verificationToken: token,
                email: normalizedEmail,
                password: regPassword,
                phone: phone.trim(),
                preferredContactChannel: contactChannel,
                apartment: apartment.trim() || null,
                supplyRelationship,
                connectionType,
                termsAccepted,
                truthDeclared,
                alertsOptIn,
                useVerifiedProfile: true
              }
        )
      });
    },
    onSuccess: () => {
      navigate('/login', {
        replace: true,
        state: {
          notice: messages.auth.registerSuccess,
          prefillEmail: normalizedEmail
        }
      });
    },
    onError: (err) => {
      if (err instanceof ApiError && err.code === 'VERIFICATION_TOKEN_INVALID') {
        setVerificationToken(null);
      }
      setFeedback({
        kind: 'error',
        text: describeApiError(
          err,
          'No pudimos completar el alta. Revisá tus datos e intentá de nuevo.'
        )
      });
    }
  });

  if (!loading && user) {
    return <Navigate to={redirectPathForUser(user)} replace />;
  }

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    setSubmitAttempted(true);
    markAllTouched();
    if (customerAlreadyRegistered) {
      return;
    }
    if (!isFormValid) {
      focusFirstInvalid(errors, REGISTER_FIELD_ORDER);
      return;
    }
    setFeedback(null);
    submitMutation.mutate();
  };

  const resetDetailsFields = () => {
    setVerificationToken(null);
    setLookupResult(null);
    setLookupError(null);
    setFeedback(null);
    setSubmitAttempted(false);
    setFirstName('');
    setLastName('');
    setDni('');
    setBirthDay('');
    setBirthMonth('');
    setBirthYear('');
    setStreetName('');
    setStreetNumber('');
    setApartment('');
    setSectorCode('');
    setMapPickFeedback(null);
    setRegPassword('');
    setRegPasswordConfirm('');
    setTruthDeclared(false);
    lastLookedUpRef.current = '';
    setTouched({});
  };

  const openProvisionalStage = () => {
    setProvisionalMode(true);
    resetDetailsFields();
    setTermsAccepted(false);
    setStageDirection('forward');
    setStage('details');
  };

  const returnToLookupStage = () => {
    setProvisionalMode(false);
    resetDetailsFields();
    setStageDirection('backward');
    setStage('lookup');
  };

  const handleLookupSubmit = (e: FormEvent) => {
    e.preventDefault();
    markTouched('customerNumber');
    void runLookup(customerNumber);
  };

  const stageAnimClass =
    stageDirection === 'forward'
      ? 'auth-stage is-forward'
      : stageDirection === 'backward'
        ? 'auth-stage is-backward'
        : 'auth-stage';

  return (
    <main id="main-content" tabIndex={-1} className="auth-shell">
      <section className="auth-split">
        <aside className={`auth-brand-panel${stage === 'lookup' ? ' is-centered' : ''}`}>
          <div className="auth-brand-inner">
            <h2>Por qué pedimos estos datos</h2>
            <p className="auth-brand-lead">
              Con tu número de cliente completamos los datos registrados del domicilio para evitar
              errores y proteger tu privacidad.
            </p>
            <figure className="auth-photo-frame">
              <img
                className="auth-photo"
                src="/images/auth-accounts-tower.webp"
                alt="Tanque elevado de agua potable de hormigón visto desde el suelo"
                width={960}
                height={640}
              />
            </figure>
            <ul className="auth-visual-list">
              <li>
                <Check size={16} aria-hidden="true" />
                <span>Mostramos tus datos parcialmente ocultos para cuidarte.</span>
              </li>
              <li>
                <Check size={16} aria-hidden="true" />
                <span>Confirmamos tu fecha de nacimiento antes de crear la cuenta.</span>
              </li>
              <li>
                <Check size={16} aria-hidden="true" />
                <span>Tu cuenta queda protegida con la contraseña que elijas.</span>
              </li>
            </ul>
          </div>
        </aside>

        <section className="auth-form-panel">
          {stage === 'lookup' ? (
            <CustomerLookupStep
              stageAnimClass={stageAnimClass}
              lookupInputRef={lookupInputRef}
              customerNumber={customerNumber}
              normalizedCustomer={normalizedCustomer}
              customerDigitsOnly={customerDigitsOnly}
              lookupLoading={lookupLoading}
              customerAlreadyRegistered={customerAlreadyRegistered}
              customerNotFound={customerNotFound}
              lookupError={lookupError}
              customerError={errors.customerNumber}
              customerTouched={Boolean(touched.customerNumber)}
              onCustomerChange={(value) => {
                setCustomerNumber(value);
                setVerificationToken(null);
                setLookupError(null);
                setFeedback(null);
              }}
              onCustomerBlur={() => {
                if (normalizedCustomer.length >= 4) {
                  markTouched('customerNumber');
                  void runLookup(customerNumber);
                }
              }}
              onSubmit={handleLookupSubmit}
              onOpenProvisional={openProvisionalStage}
            />
          ) : (
            <RegisterDetailsForm
              stageAnimClass={stageAnimClass}
              detailsHeadingRef={detailsHeadingRef}
              provisionalMode={provisionalMode}
              customerAvailable={customerAvailable}
              customerAlreadyRegistered={customerAlreadyRegistered}
              fieldsUnlocked={fieldsUnlocked}
              normalizedCustomer={normalizedCustomer}
              lookupResult={lookupResult}
              feedback={feedback}
              firstName={firstName}
              lastName={lastName}
              dni={dni}
              birthDay={birthDay}
              birthMonth={birthMonth}
              birthYear={birthYear}
              regEmail={regEmail}
              regEmailConfirm={regEmailConfirm}
              phone={phone}
              contactChannel={contactChannel}
              streetName={streetName}
              streetNumber={streetNumber}
              apartment={apartment}
              sectorCode={sectorCode}
              pickerZones={pickerZones}
              mapPickFeedback={mapPickFeedback}
              supplyRelationship={supplyRelationship}
              connectionType={connectionType}
              regPassword={regPassword}
              regPasswordConfirm={regPasswordConfirm}
              pwdState={pwdState}
              termsAccepted={termsAccepted}
              truthDeclared={truthDeclared}
              alertsOptIn={alertsOptIn}
              touched={touched}
              errors={errors}
              submitAttempted={submitAttempted}
              isFormValid={isFormValid}
              isSubmitting={submitMutation.isPending}
              onReturnToLookup={returnToLookupStage}
              onSubmit={handleSubmit}
              onMarkTouched={markTouched}
              onResetToken={() => setVerificationToken(null)}
              onFirstNameChange={setFirstName}
              onLastNameChange={setLastName}
              onDniChange={setDni}
              onBirthDayChange={setBirthDay}
              onBirthMonthChange={setBirthMonth}
              onBirthYearChange={setBirthYear}
              onEmailChange={setRegEmail}
              onEmailConfirmChange={setRegEmailConfirm}
              onPhoneChange={setPhone}
              onContactChannelChange={setContactChannel}
              onStreetNameChange={setStreetName}
              onStreetNumberChange={setStreetNumber}
              onApartmentChange={setApartment}
              onSectorChange={setSectorCode}
              onMapPickFeedbackChange={setMapPickFeedback}
              onSupplyRelationshipChange={setSupplyRelationship}
              onConnectionTypeChange={setConnectionType}
              onPasswordChange={setRegPassword}
              onPasswordConfirmChange={setRegPasswordConfirm}
              onTermsAcceptedChange={setTermsAccepted}
              onTruthDeclaredChange={setTruthDeclared}
              onAlertsOptInChange={setAlertsOptIn}
            />
          )}
        </section>
      </section>
    </main>
  );
}
