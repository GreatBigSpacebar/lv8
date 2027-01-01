export enum UserStatus {
  Active = 'Active',
  Locked = 'Locked',
  Suspended = 'Suspended',
  Archived = 'Archived',
  Deleted = 'Deleted',
}

export enum Ethnicity {
  African = 'African',
  Indian = 'Indian',
  Coloured = 'Coloured',
  White = 'White',
  Other = 'Other',
}

export enum Gender {
  Male = 'Male',
  Female = 'Female',
  Other = 'Other',
}

export type DesignationValue =
  | 'unspecified'
  | 'general'
  | 'educator:sgb'
  | 'educator:doe'
  | 'official';

export const DESIGNATION_OPTIONS: { value: DesignationValue; label: string; group: string }[] = [
  { value: 'official', label: 'Official', group: 'Department' },
  { value: 'educator:doe', label: 'Educator (DoE)', group: 'Teaching Staff' },
  { value: 'educator:sgb', label: 'Educator (SGB)', group: 'Teaching Staff' },
  { value: 'general', label: 'General', group: 'Support' },
  { value: 'unspecified', label: 'Unspecified', group: 'Other' },
];

export function formatDesignation(value: DesignationValue): string {
  return DESIGNATION_OPTIONS.find((d) => d.value === value)?.label ?? 'Unspecified';
}

export function parseDesignation(label: string): DesignationValue {
  switch (label) {
    case 'official':
    case 'educator:doe':
    case 'educator:sgb':
    case 'general':
      return label;
    default:
      return 'unspecified';
  }
}

export enum JurisdictionCategory {
  HeadOffice = 'HeadOffice',
  District = 'District',
  Circuit = 'Circuit',
  Unspecified = 'Unspecified',
}

export interface EducationJurisdiction {
  category: JurisdictionCategory;
  name: string;
}

export const ECDOE_DISTRICTS = [
  { code: 'ANE', name: 'Alfred Nzo East' },
  { code: 'ANW', name: 'Alfred Nzo West' },
  { code: 'AME', name: 'Amathole East' },
  { code: 'AMW', name: 'Amathole West' },
  { code: 'BCM', name: 'Buffalo City Metropolitan' },
  { code: 'CHE', name: 'Chris Hani East' },
  { code: 'CHW', name: 'Chris Hani West' },
  { code: 'NMB', name: 'Nelson Mandela Bay' },
  { code: 'JG', name: 'Joe Gqabi' },
  { code: 'SB', name: 'Sarah Baartman' },
  { code: 'ORTI', name: 'OR Tambo Inland' },
  { code: 'ORTC', name: 'OR Tambo Coastal' },
] as const;

export function parseJurisdiction(value: string): EducationJurisdiction {
  const trimmed = value.trim();
  if (!trimmed || trimmed === 'unspecified') {
    return { category: JurisdictionCategory.Unspecified, name: 'unspecified' };
  }
  if (trimmed === 'Head Office') {
    return { category: JurisdictionCategory.HeadOffice, name: 'Head Office' };
  }
  const district = ECDOE_DISTRICTS.find((d) => d.name === trimmed || d.code === trimmed);
  if (district) {
    return { category: JurisdictionCategory.District, name: district.name };
  }
  return { category: JurisdictionCategory.Circuit, name: trimmed };
}

export function formatJurisdiction(j: EducationJurisdiction): string {
  if (j.category === JurisdictionCategory.Unspecified) return 'Unspecified';
  if (j.category === JurisdictionCategory.HeadOffice) return 'Head Office';
  return j.name;
}

export function getDistrictCode(j: EducationJurisdiction): string {
  if (j.category === JurisdictionCategory.HeadOffice) return 'HO';
  if (j.category === JurisdictionCategory.District) {
    return ECDOE_DISTRICTS.find((d) => d.name === j.name)?.code ?? 'DST';
  }
  if (j.category === JurisdictionCategory.Circuit) return 'CMC';
  return '—';
}

export interface UserCredentials {
  email: string;
  username: string;
}

export interface UserProfile {
  firstNames: string[];
  familyName: string;
  dateOfBirth: number; // epoch seconds
  ethnicity: Ethnicity;
  gender: Gender;
  isDisabled: boolean;
  designation: DesignationValue;
  saceNumber: string | null;
  persalNumber: string | null;
  jurisdiction: EducationJurisdiction;
  contactNumbers: string[];
  contactEmails: string[];
}

export interface UserAccountMeta {
  passwordHash: string;
  salt: string;
  tsCreated: number; // epoch seconds
  tsUpdated: number; // epoch seconds
  updatePassword: boolean;
}

export interface UserAggregate {
  id: string; // UUID v7
  credentials: UserCredentials;
  profile: UserProfile;
  status: UserStatus;
  meta: UserAccountMeta;
}

export function computeFullName(user: Pick<UserAggregate, 'profile' | 'credentials'>): string {
  const parts = [
    ...user.profile.firstNames.map((n) => n.trim()),
    user.profile.familyName.trim(),
  ].filter((n) => n.length > 0);
  return parts.length > 0 ? parts.join(' ') : user.credentials.username;
}

export function computeFirstName(user: Pick<UserAggregate, 'profile' | 'credentials'>): string {
  const first = user.profile.firstNames[0]?.trim();
  return first && first.length > 0 ? first : user.credentials.username;
}

export interface Portfolio {
  userId: string;
  certificates: string[]; // Certificate codes
  badges: string[]; // Badge names
}

export interface Certificate {
  code: string;
  name: string;
  description: string;
  prerequisites: string[];
}

export interface Badge {
  name: string;
  category: string;
  description: string;
}

export type DomainEventType =
  | 'UserContactAdded'
  | 'UserProfileUpdated'
  | 'UserCredentialsUpdated'
  | 'UserStatusChanged'
  | 'UserPasswordUpdated'
  | 'UserRegistered'
  | 'UsersArchived'
  | 'ArchivedUsersDeleted'
  | 'CertificateAwarded'
  | 'CertificateRevoked'
  | 'BadgeAwarded'
  | 'BadgeRevoked';

export interface DomainEvent {
  id: string;
  type: DomainEventType;
  userId: string;
  timestamp: number; // epoch seconds
  summary: string;
  detail?: string;
}

export interface LoginRequest {
  username: string; // accepts username or primary email
  password: string;
}

export interface SignupRequest {
  email: string;
  username: string;
  password: string;
  firstName?: string;
  familyName?: string;
  designation?: DesignationValue;
  jurisdiction?: EducationJurisdiction;
}

export interface UpdatePasswordRequest {
  id: string;
  password: string;
}

export interface UpdateProfileRequest {
  id: string;
  firstNames?: string[];
  familyName?: string;
  dateOfBirth?: number;
  ethnicity?: Ethnicity;
  gender?: Gender;
  isDisabled?: boolean;
  designation?: DesignationValue;
  saceNumber?: string | null;
  persalNumber?: string | null;
  jurisdiction?: EducationJurisdiction;
  contactNumbers?: string[];
  contactEmails?: string[];
}

export interface AuthSession {
  token: string;
  userId: string;
  username: string;
  issuedAt: number;
  isRecoveryMode: boolean;
}

export type UserDomainErrorCode =
  | 'UserNotFound'
  | 'EmailAlreadyExists'
  | 'UsernameAlreadyExists'
  | 'SaceAlreadyExists'
  | 'PersalAlreadyExists'
  | 'ValidationError'
  | 'ArchivedProfileLocked'
  | 'Unauthorized'
  | 'AccountLocked'
  | 'AccountSuspended'
  | 'AccountDeleted'
  | 'PrerequisiteNotMet';

export class UserDomainError extends Error {
  readonly code: UserDomainErrorCode;

  constructor(code: UserDomainErrorCode, message: string) {
    super(message);
    this.name = 'UserDomainError';
    this.code = code;
  }
}
