import { lazy, Suspense, type FormEvent, type RefObject } from 'react';
import { AlertCircle, ArrowLeft, Check, CheckCircle2, MapPin } from 'lucide-react';
import { Link } from 'react-router-dom';
import { messages } from '../../i18n/es-AR';
import type {
  ConnectionType,
  ContactChannel,
  CustomerLookupResponse,
  SupplyRelationship
} from '../../types/identity';
import type { PublicZone } from '../../types/network';
import {
  CONNECTION_TYPES,
  CONTACT_CHANNELS,
  SECTORS,
  SECTOR_LABELS,
  SUPPLY_RELATIONSHIPS
} from '../../utils/authConstants';
import type { PasswordRule } from '../../utils/authValidation';
import { FieldError } from '../FieldError';
import { SkeletonBlock, Spinner } from '../Loading';
import { PasswordInput } from './PasswordInput';
import { RequiredMark } from './RequiredMark';

const LocationPickerMap = lazy(async () => {
  const module = await import('../LocationPickerMap');
  return { default: module.LocationPickerMap };
});

interface RegisterDetailsFormProps {
  stageAnimClass: string;
  detailsHeadingRef: RefObject<HTMLHeadingElement | null>;
  provisionalMode: boolean;
  customerAvailable: boolean;
  customerAlreadyRegistered: boolean;
  fieldsUnlocked: boolean;
  normalizedCustomer: string;
  lookupResult: CustomerLookupResponse | null;
  feedback: { kind: 'success' | 'error'; text: string } | null;
  firstName: string;
  lastName: string;
  dni: string;
  birthDay: string;
  birthMonth: string;
  birthYear: string;
  regEmail: string;
  regEmailConfirm: string;
  phone: string;
  contactChannel: ContactChannel;
  streetName: string;
  streetNumber: string;
  apartment: string;
  sectorCode: string;
  pickerZones: PublicZone[];
  mapPickFeedback: { kind: 'picked' | 'outside'; text: string } | null;
  supplyRelationship: SupplyRelationship;
  connectionType: ConnectionType;
  regPassword: string;
  regPasswordConfirm: string;
  pwdState: {
    rules: PasswordRule[];
    score: number;
    strengthLabel: string;
    strengthTone: 'weak' | 'fair' | 'strong' | 'excellent';
    allMet: boolean;
  };
  termsAccepted: boolean;
  truthDeclared: boolean;
  alertsOptIn: boolean;
  touched: Record<string, boolean>;
  errors: Record<string, string | undefined>;
  submitAttempted: boolean;
  isFormValid: boolean;
  isSubmitting: boolean;
  onReturnToLookup: () => void;
  onSubmit: (event: FormEvent) => void;
  onMarkTouched: (key: string) => void;
  onResetToken: () => void;
  onFirstNameChange: (value: string) => void;
  onLastNameChange: (value: string) => void;
  onDniChange: (value: string) => void;
  onBirthDayChange: (value: string) => void;
  onBirthMonthChange: (value: string) => void;
  onBirthYearChange: (value: string) => void;
  onEmailChange: (value: string) => void;
  onEmailConfirmChange: (value: string) => void;
  onPhoneChange: (value: string) => void;
  onContactChannelChange: (value: ContactChannel) => void;
  onStreetNameChange: (value: string) => void;
  onStreetNumberChange: (value: string) => void;
  onApartmentChange: (value: string) => void;
  onSectorChange: (value: string) => void;
  onMapPickFeedbackChange: (
    value: { kind: 'picked' | 'outside'; text: string } | null
  ) => void;
  onSupplyRelationshipChange: (value: SupplyRelationship) => void;
  onConnectionTypeChange: (value: ConnectionType) => void;
  onPasswordChange: (value: string) => void;
  onPasswordConfirmChange: (value: string) => void;
  onTermsAcceptedChange: (value: boolean) => void;
  onTruthDeclaredChange: (value: boolean) => void;
  onAlertsOptInChange: (value: boolean) => void;
}

export function RegisterDetailsForm(props: RegisterDetailsFormProps) {
  const {
    stageAnimClass,
    detailsHeadingRef,
    provisionalMode,
    customerAvailable,
    customerAlreadyRegistered,
    fieldsUnlocked,
    normalizedCustomer,
    lookupResult,
    feedback,
    touched,
    errors,
    pwdState
  } = props;

  return (
    <div key="details" className={`auth-form-inner auth-form-wide ${stageAnimClass}`}>
      <div className="auth-card-head">
        <h1 ref={detailsHeadingRef} tabIndex={-1}>
          {messages.auth.registerDetailsTitle}
        </h1>
        <p className="muted">{messages.auth.registerSubtitle}</p>
        <p className="field-hint">{messages.auth.requiredLegend}</p>
      </div>

      <div
        className={`register-context-bar${provisionalMode ? ' is-provisional' : ' is-verified'}`}
        role="status"
      >
        <span className="register-context-copy">
          {provisionalMode ? (
            <AlertCircle size={18} aria-hidden="true" />
          ) : (
            <CheckCircle2 size={18} aria-hidden="true" />
          )}
          <span>
            {provisionalMode
              ? messages.auth.provisionalModeHint
              : `Suministro N.º ${normalizedCustomer} encontrado. Confirmá tu fecha de nacimiento y completá tus datos.`}
          </span>
        </span>
        <button type="button" className="btn btn-secondary" onClick={props.onReturnToLookup}>
          <ArrowLeft size={16} aria-hidden="true" />
          <span>
            {provisionalMode ? messages.auth.backToLookupBtn : messages.auth.changeCustomerBtn}
          </span>
        </button>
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

      <form className="auth-form-stack" onSubmit={props.onSubmit} noValidate>
        <fieldset className="auth-section">
          <legend className="auth-section-head">
            <span className="auth-section-index" aria-hidden="true">
              1
            </span>
            <span>{messages.auth.sectionIdentity}</span>
          </legend>
          <div className="form-grid">
            <div className="field">
              <label htmlFor="reg-first-name">
                {messages.auth.firstName}
                {provisionalMode && <RequiredMark />}
              </label>
              <input
                id="reg-first-name"
                className={provisionalMode ? 'input' : 'input mono'}
                autoComplete="given-name"
                value={provisionalMode ? props.firstName : (lookupResult?.firstName ?? '')}
                readOnly={!provisionalMode}
                onChange={(e) => {
                  if (provisionalMode) {
                    props.onFirstNameChange(e.target.value);
                    props.onResetToken();
                  }
                }}
                onBlur={() => {
                  if (provisionalMode) props.onMarkTouched('firstName');
                }}
                aria-invalid={Boolean(provisionalMode && touched.firstName && errors.firstName)}
                aria-describedby={
                  provisionalMode && touched.firstName && errors.firstName
                    ? 'reg-first-name-error'
                    : undefined
                }
              />
              {provisionalMode ? (
                <FieldError
                  id="reg-first-name-error"
                  message={touched.firstName ? errors.firstName : undefined}
                />
              ) : (
                customerAvailable && (
                  <span className="field-hint">{messages.auth.customerMaskedNote}</span>
                )
              )}
            </div>
            <div className="field">
              <label htmlFor="reg-last-name">
                {messages.auth.lastName}
                {provisionalMode && <RequiredMark />}
              </label>
              <input
                id="reg-last-name"
                className={provisionalMode ? 'input' : 'input mono'}
                autoComplete="family-name"
                value={provisionalMode ? props.lastName : (lookupResult?.lastName ?? '')}
                readOnly={!provisionalMode}
                onChange={(e) => {
                  if (provisionalMode) {
                    props.onLastNameChange(e.target.value);
                    props.onResetToken();
                  }
                }}
                onBlur={() => {
                  if (provisionalMode) props.onMarkTouched('lastName');
                }}
                aria-invalid={Boolean(provisionalMode && touched.lastName && errors.lastName)}
                aria-describedby={
                  provisionalMode && touched.lastName && errors.lastName
                    ? 'reg-last-name-error'
                    : undefined
                }
              />
              {provisionalMode ? (
                <FieldError
                  id="reg-last-name-error"
                  message={touched.lastName ? errors.lastName : undefined}
                />
              ) : (
                customerAvailable && (
                  <span className="field-hint">{messages.auth.customerMaskedNote}</span>
                )
              )}
            </div>
            <div className="field">
              <label htmlFor="verify-dni">
                {messages.auth.dni}
                {provisionalMode && <RequiredMark />}
              </label>
              <input
                id="verify-dni"
                className="input mono"
                inputMode={provisionalMode ? 'numeric' : undefined}
                value={provisionalMode ? props.dni : (lookupResult?.dni ?? '')}
                readOnly={!provisionalMode}
                onChange={(e) => {
                  if (provisionalMode) {
                    props.onDniChange(e.target.value);
                    props.onResetToken();
                  }
                }}
                onBlur={() => {
                  if (provisionalMode) props.onMarkTouched('dni');
                }}
                aria-invalid={Boolean(provisionalMode && touched.dni && errors.dni)}
                aria-describedby={
                  provisionalMode && touched.dni && errors.dni ? 'verify-dni-error' : undefined
                }
              />
              {provisionalMode ? (
                <FieldError id="verify-dni-error" message={touched.dni ? errors.dni : undefined} />
              ) : (
                customerAvailable && (
                  <span className="field-hint">{messages.auth.customerMaskedNote}</span>
                )
              )}
            </div>
            <div className="field field-full">
              <fieldset className="birth-date-fieldset">
                <legend>
                  {messages.auth.birthDate}
                  <RequiredMark />
                </legend>
                <div className="birth-date-grid">
                  <div className="field">
                    <label htmlFor="verify-birth-day">{messages.auth.birthDay}</label>
                    <input
                      id="verify-birth-day"
                      className="input mono"
                      inputMode="numeric"
                      maxLength={2}
                      autoComplete="bday-day"
                      value={props.birthDay}
                      onChange={(e) => {
                        props.onBirthDayChange(e.target.value.replace(/\D/g, '').slice(0, 2));
                        props.onResetToken();
                      }}
                      onBlur={() => props.onMarkTouched('birthDate')}
                      aria-invalid={Boolean(
                        fieldsUnlocked && touched.birthDate && errors.birthDate
                      )}
                      aria-describedby={
                        fieldsUnlocked && touched.birthDate && errors.birthDate
                          ? 'verify-birth-error'
                          : undefined
                      }
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="verify-birth-month">{messages.auth.birthMonth}</label>
                    <input
                      id="verify-birth-month"
                      className="input mono"
                      inputMode="numeric"
                      maxLength={2}
                      autoComplete="bday-month"
                      value={props.birthMonth}
                      onChange={(e) => {
                        props.onBirthMonthChange(e.target.value.replace(/\D/g, '').slice(0, 2));
                        props.onResetToken();
                      }}
                      onBlur={() => props.onMarkTouched('birthDate')}
                      aria-invalid={Boolean(
                        fieldsUnlocked && touched.birthDate && errors.birthDate
                      )}
                      aria-describedby={
                        fieldsUnlocked && touched.birthDate && errors.birthDate
                          ? 'verify-birth-error'
                          : undefined
                      }
                    />
                  </div>
                  <div className="field">
                    <label htmlFor="verify-birth-year">{messages.auth.birthYear}</label>
                    <input
                      id="verify-birth-year"
                      className="input mono"
                      inputMode="numeric"
                      maxLength={4}
                      autoComplete="bday-year"
                      value={props.birthYear}
                      onChange={(e) => {
                        props.onBirthYearChange(e.target.value.replace(/\D/g, '').slice(0, 4));
                        props.onResetToken();
                      }}
                      onBlur={() => props.onMarkTouched('birthDate')}
                      aria-invalid={Boolean(
                        fieldsUnlocked && touched.birthDate && errors.birthDate
                      )}
                      aria-describedby={
                        fieldsUnlocked && touched.birthDate && errors.birthDate
                          ? 'verify-birth-error'
                          : undefined
                      }
                    />
                  </div>
                </div>
                <FieldError
                  id="verify-birth-error"
                  message={fieldsUnlocked && touched.birthDate ? errors.birthDate : undefined}
                />
              </fieldset>
            </div>
          </div>
        </fieldset>

        <fieldset className="auth-section">
          <legend className="auth-section-head">
            <span className="auth-section-index" aria-hidden="true">
              2
            </span>
            <span>{messages.auth.sectionContact}</span>
          </legend>
          <div className="form-grid">
            <div className="field">
              <label htmlFor="reg-email">
                {messages.auth.email}
                <RequiredMark />
              </label>
              <input
                id="reg-email"
                type="email"
                className="input"
                autoComplete="email"
                value={props.regEmail}
                onChange={(e) => props.onEmailChange(e.target.value)}
                onBlur={() => props.onMarkTouched('email')}
                aria-invalid={Boolean(fieldsUnlocked && touched.email && errors.email)}
                aria-describedby={
                  fieldsUnlocked && touched.email && errors.email ? 'reg-email-error' : undefined
                }
              />
              <FieldError
                id="reg-email-error"
                message={fieldsUnlocked && touched.email ? errors.email : undefined}
              />
            </div>
            <div className="field">
              <label htmlFor="reg-email-confirm">
                {messages.auth.confirmEmail}
                <RequiredMark />
              </label>
              <input
                id="reg-email-confirm"
                type="email"
                className="input"
                autoComplete="email"
                value={props.regEmailConfirm}
                onChange={(e) => {
                  props.onEmailConfirmChange(e.target.value);
                  if (e.target.value.length > 0) props.onMarkTouched('emailConfirm');
                }}
                onBlur={() => props.onMarkTouched('emailConfirm')}
                aria-invalid={Boolean(
                  fieldsUnlocked && touched.emailConfirm && errors.emailConfirm
                )}
                aria-describedby={
                  fieldsUnlocked && touched.emailConfirm && errors.emailConfirm
                    ? 'reg-email-confirm-error'
                    : undefined
                }
              />
              <FieldError
                id="reg-email-confirm-error"
                message={fieldsUnlocked && touched.emailConfirm ? errors.emailConfirm : undefined}
              />
            </div>
            <div className="field">
              <label htmlFor="reg-phone">
                {messages.auth.phone}
                <RequiredMark />
              </label>
              <input
                id="reg-phone"
                type="tel"
                className="input mono"
                autoComplete="tel"
                value={props.phone}
                onChange={(e) => props.onPhoneChange(e.target.value)}
                onBlur={() => props.onMarkTouched('phone')}
                aria-invalid={Boolean(fieldsUnlocked && touched.phone && errors.phone)}
                aria-describedby={
                  fieldsUnlocked && touched.phone && errors.phone ? 'reg-phone-error' : undefined
                }
              />
              <FieldError
                id="reg-phone-error"
                message={fieldsUnlocked && touched.phone ? errors.phone : undefined}
              />
            </div>
            <div className="field">
              <label htmlFor="reg-channel">{messages.auth.contactChannel}</label>
              <select
                id="reg-channel"
                className="select"
                value={props.contactChannel}
                onChange={(e) => props.onContactChannelChange(e.target.value as ContactChannel)}
              >
                {CONTACT_CHANNELS.map((item) => (
                  <option key={item.value} value={item.value}>
                    {item.label}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </fieldset>

        <fieldset className="auth-section">
          <legend className="auth-section-head">
            <span className="auth-section-index" aria-hidden="true">
              3
            </span>
            <span>{messages.auth.sectionAddress}</span>
          </legend>
          <div className="form-grid">
            <div className="field">
              <label htmlFor="reg-street">
                {messages.auth.streetName}
                {provisionalMode && <RequiredMark />}
              </label>
              <input
                id="reg-street"
                className={provisionalMode ? 'input' : 'input mono'}
                autoComplete="address-line1"
                value={provisionalMode ? props.streetName : (lookupResult?.streetName ?? '')}
                readOnly={!provisionalMode}
                onChange={(e) => {
                  if (provisionalMode) props.onStreetNameChange(e.target.value);
                }}
                onBlur={() => {
                  if (provisionalMode) props.onMarkTouched('streetName');
                }}
                aria-invalid={Boolean(provisionalMode && touched.streetName && errors.streetName)}
                aria-describedby={
                  provisionalMode && touched.streetName && errors.streetName
                    ? 'reg-street-error'
                    : undefined
                }
              />
              {provisionalMode ? (
                <FieldError
                  id="reg-street-error"
                  message={touched.streetName ? errors.streetName : undefined}
                />
              ) : (
                customerAvailable && (
                  <span className="field-hint">{messages.auth.customerMaskedNote}</span>
                )
              )}
            </div>
            <div className="field">
              <label htmlFor="reg-street-number">
                {messages.auth.streetNumber}
                {provisionalMode && <RequiredMark />}
              </label>
              <input
                id="reg-street-number"
                className="input mono"
                inputMode={provisionalMode ? 'numeric' : undefined}
                value={provisionalMode ? props.streetNumber : (lookupResult?.streetNumber ?? '')}
                readOnly={!provisionalMode}
                onChange={(e) => {
                  if (provisionalMode) props.onStreetNumberChange(e.target.value);
                }}
                onBlur={() => {
                  if (provisionalMode) props.onMarkTouched('streetNumber');
                }}
                aria-invalid={Boolean(
                  provisionalMode && touched.streetNumber && errors.streetNumber
                )}
                aria-describedby={
                  provisionalMode && touched.streetNumber && errors.streetNumber
                    ? 'reg-street-number-error'
                    : undefined
                }
              />
              {provisionalMode ? (
                <FieldError
                  id="reg-street-number-error"
                  message={touched.streetNumber ? errors.streetNumber : undefined}
                />
              ) : (
                customerAvailable && (
                  <span className="field-hint">{messages.auth.customerMaskedNote}</span>
                )
              )}
            </div>
            <div className="field">
              <label htmlFor="reg-apartment">{messages.auth.apartment}</label>
              <input
                id="reg-apartment"
                className="input"
                value={props.apartment}
                onChange={(e) => props.onApartmentChange(e.target.value)}
              />
            </div>
            <div className="field">
              <label htmlFor="reg-sector">
                {messages.auth.sector}
                {provisionalMode && <RequiredMark />}
              </label>
              <select
                id="reg-sector"
                className={provisionalMode ? 'select' : 'select masked-select'}
                value={provisionalMode ? props.sectorCode : (lookupResult?.sectorCode ?? '')}
                disabled={!provisionalMode}
                onChange={(e) => {
                  if (provisionalMode) {
                    props.onSectorChange(e.target.value);
                    props.onMapPickFeedbackChange(null);
                    props.onMarkTouched('sectorCode');
                  }
                }}
                onBlur={() => {
                  if (provisionalMode) props.onMarkTouched('sectorCode');
                }}
                aria-invalid={Boolean(provisionalMode && touched.sectorCode && errors.sectorCode)}
                aria-describedby={
                  provisionalMode && touched.sectorCode && errors.sectorCode
                    ? 'reg-sector-error'
                    : undefined
                }
              >
                <option value="">
                  {provisionalMode ? messages.auth.sectorPlaceholder : ''}
                </option>
                {SECTORS.map((item) => (
                  <option key={item.code} value={item.code}>
                    {item.label}
                  </option>
                ))}
              </select>
              {provisionalMode ? (
                <FieldError
                  id="reg-sector-error"
                  message={touched.sectorCode ? errors.sectorCode : undefined}
                />
              ) : (
                customerAvailable && (
                  <span className="field-hint">{messages.auth.customerMaskedNote}</span>
                )
              )}
            </div>
            {provisionalMode && (
              <div className="field field-full location-picker-block">
                <span className="location-picker-heading">
                  <MapPin size={16} aria-hidden="true" />
                  <span>{messages.auth.mapPickerLabel}</span>
                </span>
                <span className="field-hint">{messages.auth.mapPickerHint}</span>
                <Suspense fallback={<SkeletonBlock height={240} />}>
                  <LocationPickerMap
                    zones={props.pickerZones}
                    selectedZoneCode={props.sectorCode}
                    labelByCode={SECTOR_LABELS}
                    onPickLocation={({ zoneCode }) => {
                      if (zoneCode) {
                        props.onSectorChange(zoneCode);
                        props.onMarkTouched('sectorCode');
                        props.onMapPickFeedbackChange({
                          kind: 'picked',
                          text: `${messages.auth.mapPickerPicked} ${SECTOR_LABELS[zoneCode] ?? zoneCode}`
                        });
                      } else {
                        props.onMapPickFeedbackChange({
                          kind: 'outside',
                          text: messages.auth.mapPickerOutside
                        });
                      }
                    }}
                  />
                </Suspense>
                {props.mapPickFeedback && (
                  <span
                    className={`location-picker-status ${props.mapPickFeedback.kind === 'picked' ? 'is-picked' : 'is-outside'}`}
                    role={props.mapPickFeedback.kind === 'outside' ? 'alert' : 'status'}
                  >
                    {props.mapPickFeedback.kind === 'picked' ? (
                      <CheckCircle2 size={16} aria-hidden="true" />
                    ) : (
                      <AlertCircle size={16} aria-hidden="true" />
                    )}
                    <span>{props.mapPickFeedback.text}</span>
                  </span>
                )}
              </div>
            )}
            <div className="field">
              <label htmlFor="reg-relationship">{messages.auth.supplyRelationship}</label>
              <select
                id="reg-relationship"
                className="select"
                value={props.supplyRelationship}
                onChange={(e) =>
                  props.onSupplyRelationshipChange(e.target.value as SupplyRelationship)
                }
              >
                {SUPPLY_RELATIONSHIPS.map((item) => (
                  <option key={item.value} value={item.value}>
                    {item.label}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="reg-connection-type">{messages.auth.connectionType}</label>
              <select
                id="reg-connection-type"
                className="select"
                value={props.connectionType}
                onChange={(e) => props.onConnectionTypeChange(e.target.value as ConnectionType)}
              >
                {CONNECTION_TYPES.map((item) => (
                  <option key={item.value} value={item.value}>
                    {item.label}
                  </option>
                ))}
              </select>
            </div>
          </div>
        </fieldset>

        <fieldset className="auth-section">
          <legend className="auth-section-head">
            <span className="auth-section-index" aria-hidden="true">
              4
            </span>
            <span>{messages.auth.sectionAccess}</span>
          </legend>
          <div className="form-grid">
            <div className="field field-full">
              <label htmlFor="reg-password">
                {messages.auth.password}
                <RequiredMark />
              </label>
              <PasswordInput
                id="reg-password"
                value={props.regPassword}
                onChange={props.onPasswordChange}
                onBlur={() => props.onMarkTouched('password')}
                autoComplete="new-password"
                ariaInvalid={Boolean(fieldsUnlocked && touched.password && errors.password)}
                ariaDescribedBy={
                  fieldsUnlocked && touched.password && errors.password
                    ? 'reg-password-rules reg-password-error'
                    : 'reg-password-rules'
                }
              />
              <div className="strength-row" aria-live="polite">
                <div className="strength-track" aria-hidden="true">
                  <div
                    className={`strength-fill strength-${pwdState.strengthTone}`}
                    style={{ width: `${(pwdState.score / 5) * 100}%` }}
                  />
                </div>
                <span className="strength-label">
                  {props.regPassword.length > 0 ? pwdState.strengthLabel : 'Sin ingresar'}
                </span>
              </div>
              <ul id="reg-password-rules" className="password-rules">
                {pwdState.rules.map((rule) => (
                  <li key={rule.id} className={rule.met ? 'met' : ''}>
                    <Check size={13} aria-hidden="true" />
                    <span>{rule.label}</span>
                  </li>
                ))}
              </ul>
              <FieldError
                id="reg-password-error"
                message={fieldsUnlocked && touched.password ? errors.password : undefined}
              />
            </div>

            <div className="field field-full">
              <label htmlFor="reg-password-confirm">
                {messages.auth.confirmPassword}
                <RequiredMark />
              </label>
              <PasswordInput
                id="reg-password-confirm"
                value={props.regPasswordConfirm}
                onChange={(value) => {
                  props.onPasswordConfirmChange(value);
                  if (value.length > 0) props.onMarkTouched('passwordConfirm');
                }}
                onBlur={() => props.onMarkTouched('passwordConfirm')}
                autoComplete="new-password"
                ariaInvalid={Boolean(
                  fieldsUnlocked && touched.passwordConfirm && errors.passwordConfirm
                )}
                ariaDescribedBy={
                  fieldsUnlocked && touched.passwordConfirm && errors.passwordConfirm
                    ? 'reg-confirm-error'
                    : undefined
                }
              />
              <FieldError
                id="reg-confirm-error"
                message={
                  fieldsUnlocked && touched.passwordConfirm ? errors.passwordConfirm : undefined
                }
              />
            </div>

            <div className="field-full auth-check-stack">
              <div className="auth-check-wrap">
                <label className="auth-check" htmlFor="reg-terms">
                  <input
                    id="reg-terms"
                    type="checkbox"
                    checked={props.termsAccepted}
                    onChange={(e) => {
                      props.onTermsAcceptedChange(e.target.checked);
                      props.onMarkTouched('termsAccepted');
                    }}
                    aria-required="true"
                    aria-invalid={Boolean(
                      fieldsUnlocked && touched.termsAccepted && errors.termsAccepted
                    )}
                    aria-describedby={
                      fieldsUnlocked && touched.termsAccepted && errors.termsAccepted
                        ? 'reg-terms-error'
                        : undefined
                    }
                  />
                  <span>
                    Acepto las{' '}
                    <Link to="/terms" target="_blank" rel="noopener noreferrer">
                      Condiciones de uso
                    </Link>{' '}
                    y la{' '}
                    <Link to="/privacy" target="_blank" rel="noopener noreferrer">
                      Política de privacidad
                    </Link>
                    .<span className="required-mark" aria-hidden="true">*</span>
                  </span>
                </label>
                <FieldError
                  id="reg-terms-error"
                  message={
                    fieldsUnlocked && touched.termsAccepted ? errors.termsAccepted : undefined
                  }
                />
              </div>
              <div className="auth-check-wrap">
                <label className="auth-check" htmlFor="reg-truth">
                  <input
                    id="reg-truth"
                    type="checkbox"
                    checked={props.truthDeclared}
                    onChange={(e) => {
                      props.onTruthDeclaredChange(e.target.checked);
                      props.onMarkTouched('truthDeclared');
                    }}
                    aria-required="true"
                    aria-invalid={Boolean(
                      fieldsUnlocked && touched.truthDeclared && errors.truthDeclared
                    )}
                    aria-describedby={
                      fieldsUnlocked && touched.truthDeclared && errors.truthDeclared
                        ? 'reg-truth-error'
                        : undefined
                    }
                  />
                  <span>
                    {messages.auth.truthDeclaration}
                    <span className="required-mark" aria-hidden="true">*</span>
                  </span>
                </label>
                <FieldError
                  id="reg-truth-error"
                  message={
                    fieldsUnlocked && touched.truthDeclared ? errors.truthDeclared : undefined
                  }
                />
              </div>
              <label className="auth-check" htmlFor="reg-alerts">
                <input
                  id="reg-alerts"
                  type="checkbox"
                  checked={props.alertsOptIn}
                  onChange={(e) => props.onAlertsOptInChange(e.target.checked)}
                />
                <span>{messages.auth.alertsOptIn}</span>
              </label>
            </div>
          </div>
        </fieldset>

        <div className="auth-submit-row">
          {props.submitAttempted && !props.isFormValid && !customerAlreadyRegistered && (
            <p className="field-error submit-missing-hint" role="alert">
              <AlertCircle size={15} aria-hidden="true" />
              <span>{messages.auth.submitMissingHint}</span>
            </p>
          )}
          <button
            type="submit"
            className="btn btn-primary btn-block"
            disabled={props.isSubmitting || customerAlreadyRegistered}
          >
            {props.isSubmitting && <Spinner />}
            <span>{messages.auth.registerBtn}</span>
          </button>
        </div>
      </form>

      <p className="auth-switch">
        <span>¿Ya tenés cuenta? </span>
        <Link to="/login">Iniciar sesión</Link>
      </p>
    </div>
  );
}
