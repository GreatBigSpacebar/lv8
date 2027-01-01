import {
  DomainEvent,
  Ethnicity,
  Gender,
  JurisdictionCategory,
  Portfolio,
  UserAggregate,
  UserStatus,
} from '../domain/types';
import { generateUuidV7 } from '../domain/validation';
import { generateSaltHex, hashPassword } from './crypto';

export interface SeedBundle {
  users: UserAggregate[];
  portfolios: Portfolio[];
  events: DomainEvent[];
}

export const DEMO_ACCESS_NOTE = 'Elevate2027!';

async function makeMeta(tsCreated: number, tsUpdated: number, updatePassword = false) {
  const salt = generateSaltHex(16);
  const passwordHash = await hashPassword(DEMO_ACCESS_NOTE, salt);
  return { passwordHash, salt, tsCreated, tsUpdated, updatePassword };
}

export async function buildInitialSeed(): Promise<SeedBundle> {
  const now = Math.floor(Date.now() / 1000);
  const day = 86400;

  const siphoId = generateUuidV7();
  const nandiId = generateUuidV7();
  const thaboId = generateUuidV7();
  const anelleId = generateUuidV7();
  const lungeloId = generateUuidV7();
  const priyaId = generateUuidV7();
  const pieterId = generateUuidV7();

  const users: UserAggregate[] = [
    {
      id: siphoId,
      credentials: {
        email: 'sipho.dlamini@ecdoe.org.za',
        username: 'sdlamini',
      },
      profile: {
        firstNames: ['Sipho', 'John'],
        familyName: 'Dlamini',
        dateOfBirth: Math.floor(Date.UTC(1984, 3, 14) / 1000),
        ethnicity: Ethnicity.African,
        gender: Gender.Male,
        isDisabled: false,
        designation: 'official',
        saceNumber: '12048912',
        persalNumber: '84920144',
        jurisdiction: { category: JurisdictionCategory.HeadOffice, name: 'Head Office' },
        contactNumbers: ['+27825158949', '0406084200'],
        contactEmails: ['s.dlamini.personal@example.org'],
      },
      status: UserStatus.Active,
      meta: await makeMeta(now - day * 180, now - day * 3, false),
    },
    {
      id: nandiId,
      credentials: {
        email: 'nandi.mokoena@ecdoe.org.za',
        username: 'nmokoena',
      },
      profile: {
        firstNames: ['Nandi'],
        familyName: 'Mokoena',
        dateOfBirth: Math.floor(Date.UTC(1989, 7, 22) / 1000),
        ethnicity: Ethnicity.African,
        gender: Gender.Female,
        isDisabled: false,
        designation: 'educator:doe',
        saceNumber: '13490122',
        persalNumber: '77219083',
        jurisdiction: {
          category: JurisdictionCategory.District,
          name: 'Buffalo City Metropolitan',
        },
        contactNumbers: ['+27834129004'],
        contactEmails: [],
      },
      status: UserStatus.Active,
      meta: await makeMeta(now - day * 140, now - day * 11, false),
    },
    {
      id: thaboId,
      credentials: {
        email: 'thabo.ndlovu@ecdoe.org.za',
        username: 'tndlovu',
      },
      profile: {
        firstNames: ['Thabo', 'Samuel'],
        familyName: 'Ndlovu',
        dateOfBirth: Math.floor(Date.UTC(1979, 10, 5) / 1000),
        ethnicity: Ethnicity.African,
        gender: Gender.Male,
        isDisabled: false,
        designation: 'educator:doe',
        saceNumber: '10884321',
        persalNumber: '62049177',
        jurisdiction: {
          category: JurisdictionCategory.District,
          name: 'Alfred Nzo East',
        },
        contactNumbers: ['0724418209'],
        contactEmails: ['thabo.ndlovu@schoolmail.za'],
      },
      status: UserStatus.Active,
      meta: await makeMeta(now - day * 120, now - day * 7, true),
    },
    {
      id: anelleId,
      credentials: {
        email: 'anelle.botha@ecdoe.org.za',
        username: 'abotha',
      },
      profile: {
        firstNames: ['Anelle'],
        familyName: 'Botha',
        dateOfBirth: Math.floor(Date.UTC(1991, 1, 18) / 1000),
        ethnicity: Ethnicity.White,
        gender: Gender.Female,
        isDisabled: false,
        designation: 'educator:sgb',
        saceNumber: '15022894',
        persalNumber: null,
        jurisdiction: {
          category: JurisdictionCategory.District,
          name: 'Nelson Mandela Bay',
        },
        contactNumbers: ['+27849013345'],
        contactEmails: [],
      },
      status: UserStatus.Active,
      meta: await makeMeta(now - day * 90, now - day * 19, false),
    },
    {
      id: priyaId,
      credentials: {
        email: 'priya.naidoo@ecdoe.org.za',
        username: 'pnaidoo',
      },
      profile: {
        firstNames: ['Priya', 'Devi'],
        familyName: 'Naidoo',
        dateOfBirth: Math.floor(Date.UTC(1986, 5, 30) / 1000),
        ethnicity: Ethnicity.Indian,
        gender: Gender.Female,
        isDisabled: true,
        designation: 'official',
        saceNumber: '11982041',
        persalNumber: '81409215',
        jurisdiction: {
          category: JurisdictionCategory.District,
          name: 'OR Tambo Coastal',
        },
        contactNumbers: ['+27795542108'],
        contactEmails: [],
      },
      status: UserStatus.Locked,
      meta: await makeMeta(now - day * 200, now - day * 5, false),
    },
    {
      id: lungeloId,
      credentials: {
        email: 'lungelo.khumalo@ecdoe.org.za',
        username: 'lkhumalo',
      },
      profile: {
        firstNames: ['Lungelo'],
        familyName: 'Khumalo',
        dateOfBirth: Math.floor(Date.UTC(1982, 8, 12) / 1000),
        ethnicity: Ethnicity.African,
        gender: Gender.Male,
        isDisabled: false,
        designation: 'general',
        saceNumber: null,
        persalNumber: '71904412',
        jurisdiction: {
          category: JurisdictionCategory.Circuit,
          name: 'King Sabata Dalindyebo CMC',
        },
        contactNumbers: ['0813329044'],
        contactEmails: [],
      },
      status: UserStatus.Suspended,
      meta: await makeMeta(now - day * 240, now - day * 15, false),
    },
    {
      id: pieterId,
      credentials: {
        email: 'pieter.adams@ecdoe.org.za',
        username: 'padams',
      },
      profile: {
        firstNames: ['Pieter', 'Willem'],
        familyName: 'Adams',
        dateOfBirth: Math.floor(Date.UTC(1964, 11, 3) / 1000),
        ethnicity: Ethnicity.Coloured,
        gender: Gender.Male,
        isDisabled: false,
        designation: 'educator:doe',
        saceNumber: '09441820',
        persalNumber: '48201944',
        jurisdiction: {
          category: JurisdictionCategory.District,
          name: 'Sarah Baartman',
        },
        contactNumbers: ['+27827714500'],
        contactEmails: ['pieter.adams.retired@example.org'],
      },
      status: UserStatus.Archived,
      meta: await makeMeta(now - day * 420, now - day * 95, false),
    },
  ];

  const portfolios: Portfolio[] = [
    {
      userId: siphoId,
      certificates: ['EC-FND-101', 'EC-DIG-102', 'EC-CUR-201', 'EC-LED-202'],
      badges: ['SACE Verified Educator', 'District Mentor', 'Data Stewardship'],
    },
    {
      userId: nandiId,
      certificates: ['EC-FND-101', 'EC-DIG-102', 'EC-CUR-201'],
      badges: ['SACE Verified Educator', 'Digital Champion'],
    },
    {
      userId: thaboId,
      certificates: ['EC-FND-101', 'EC-INC-203'],
      badges: ['SACE Verified Educator', 'Inclusive Practice Advocate'],
    },
    {
      userId: anelleId,
      certificates: ['EC-FND-101'],
      badges: ['SACE Verified Educator'],
    },
    {
      userId: priyaId,
      certificates: ['EC-FND-101', 'EC-CUR-201', 'EC-INC-203'],
      badges: ['Assessment Moderator', 'District Mentor'],
    },
    {
      userId: lungeloId,
      certificates: ['EC-FND-101'],
      badges: ['Data Stewardship'],
    },
    {
      userId: pieterId,
      certificates: ['EC-FND-101', 'EC-CUR-201'],
      badges: ['SACE Verified Educator', 'Assessment Moderator'],
    },
  ];

  const events: DomainEvent[] = [
    {
      id: generateUuidV7(),
      type: 'CertificateAwarded',
      userId: siphoId,
      timestamp: now - day * 3,
      summary: 'Certificate EC-LED-202 awarded to Sipho John Dlamini',
      detail: 'Circuit Instructional Leadership',
    },
    {
      id: generateUuidV7(),
      type: 'UserContactAdded',
      userId: siphoId,
      timestamp: now - day * 6,
      summary: 'Contact number added for Sipho John Dlamini',
      detail: '0406084200',
    },
    {
      id: generateUuidV7(),
      type: 'UserStatusChanged',
      userId: priyaId,
      timestamp: now - day * 5,
      summary: 'Account status changed to Locked for pnaidoo',
      detail: 'Sign-in blocked pending security review',
    },
    {
      id: generateUuidV7(),
      type: 'UserStatusChanged',
      userId: lungeloId,
      timestamp: now - day * 15,
      summary: 'Account status changed to Suspended for lkhumalo',
    },
    {
      id: generateUuidV7(),
      type: 'UsersArchived',
      userId: pieterId,
      timestamp: now - day * 95,
      summary: 'Account padams archived',
      detail: 'Profile edits locked; read-only recovery sign-in allowed',
    },
    {
      id: generateUuidV7(),
      type: 'BadgeAwarded',
      userId: nandiId,
      timestamp: now - day * 11,
      summary: 'Badge Digital Champion awarded to Nandi Mokoena',
    },
  ];

  return { users, portfolios, events };
}
