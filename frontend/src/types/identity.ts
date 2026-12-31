export interface UserSummary {
  id: string;
  email: string;
  fullName: string;
  roles: string[];
  customerNumber: string | null;
  address?: string | null;
  zoneCode?: string | null;
  enabled: boolean;
  verificationStatus?: 'VERIFIED' | 'PENDING';
}

export interface CrewMember {
  id: string;
  fullName: string;
}

export type ContactChannel = 'EMAIL' | 'WHATSAPP' | 'SMS';

export type SupplyRelationship = 'OWNER' | 'TENANT' | 'FAMILY' | 'REPRESENTATIVE';

export type ConnectionType = 'RESIDENTIAL' | 'COMMERCIAL' | 'INSTITUTIONAL';

export interface CustomerLookupResponse {
  status: 'AVAILABLE' | 'ALREADY_REGISTERED' | 'NOT_FOUND';
  firstName: string | null;
  lastName: string | null;
  dni: string | null;
  streetName: string | null;
  streetNumber: string | null;
  sectorCode: string | null;
}
