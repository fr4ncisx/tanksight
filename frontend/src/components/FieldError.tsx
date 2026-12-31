import { AlertCircle } from 'lucide-react';

export function FieldError({ id, message }: { id: string; message?: string }) {
  if (!message) {
    return null;
  }
  return (
    <span id={id} className="field-error" role="alert">
      <AlertCircle size={13} aria-hidden="true" />
      <span>{message}</span>
    </span>
  );
}

export function focusFirstInvalid(
  errors: Record<string, string | undefined>,
  fieldOrder: ReadonlyArray<{ key: string; id: string }>
): void {
  const first = fieldOrder.find((item) => Boolean(errors[item.key]));
  if (!first) {
    return;
  }
  const el = document.getElementById(first.id);
  if (el instanceof HTMLElement) {
    el.focus();
  }
}
