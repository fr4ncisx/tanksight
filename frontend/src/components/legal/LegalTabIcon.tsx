import { Eye, FileText, ShieldCheck } from 'lucide-react';
import type { LegalTabKey } from './legalMeta';

export function LegalTabIcon({ tab }: { tab: LegalTabKey }) {
  if (tab === 'terms') {
    return <FileText size={15} aria-hidden="true" />;
  }
  if (tab === 'transparency') {
    return <Eye size={15} aria-hidden="true" />;
  }
  return <ShieldCheck size={15} aria-hidden="true" />;
}
