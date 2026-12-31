import type { messages } from '../i18n/es-AR';

export type ComplaintStatus = keyof typeof messages.complaintStatus;

export interface ComplaintCategory {
  id: string;
  code: string;
  name: string;
  description: string;
}

export interface Complaint {
  id: string;
  customerNumber: string;
  addressSnapshot: string;
  zoneCode: string;
  categoryName: string;
  description: string;
  status: ComplaintStatus;
  createdAt?: string;
}

export interface CrewAssignment {
  id: string;
  complaintId: string;
  status: 'ASSIGNED' | 'IN_PROGRESS' | 'RESOLVED';
  resolutionNotes: string | null;
  createdAt: string;
  customerNumber?: string | null;
  addressSnapshot?: string | null;
  zoneCode?: string | null;
  categoryName?: string | null;
  complaintDescription?: string | null;
}
