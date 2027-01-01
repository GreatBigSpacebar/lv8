import { findBadge, findCertificate } from '../domain/catalog';
import {
  AuthSession,
  DomainEvent,
  DomainEventType,
  EducationJurisdiction,
  Portfolio,
  SignupRequest,
  UpdateProfileRequest,
  UserAggregate,
  UserCredentials,
  UserDomainError,
  UserStatus,
  computeFullName,
  formatJurisdiction,
} from '../domain/types';
import {
  FAMILY_NAME_MAX_LENGTH,
  FIRST_NAME_MAX_LENGTH,
  JURISDICTION_MAX_LENGTH,
  PERSAL_MAX_LENGTH,
  SACE_MAX_LENGTH,
  generateUuidV7,
  isValidContactNumber,
  isValidEmail,
  isValidUsername,
} from '../domain/validation';
import { createSessionToken, generateSaltHex, hashPassword, verifyPassword } from './crypto';
import { buildInitialSeed } from './seed';

const STORAGE_KEYS = {
  users: 'elevate.users.v1',
  portfolios: 'elevate.portfolios.v1',
  events: 'elevate.events.v1',
  session: 'elevate.session.v1',
} as const;

export interface ElevateDataState {
  users: UserAggregate[];
  portfolios: Portfolio[];
  events: DomainEvent[];
  session: AuthSession | null;
}

function readJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) return fallback;
    return JSON.parse(raw) as T;
  } catch {
    return fallback;
  }
}

function writeJson<T>(key: string, value: T): void {
  localStorage.setItem(key, JSON.stringify(value));
}

function nowEpoch(): number {
  return Math.floor(Date.now() / 1000);
}

function makeEvent(
  type: DomainEventType,
  userId: string,
  summary: string,
  detail?: string,
): DomainEvent {
  return {
    id: generateUuidV7(),
    type,
    userId,
    timestamp: nowEpoch(),
    summary,
    detail,
  };
}

export async function loadOrSeedStore(): Promise<ElevateDataState> {
  const existingUsers = readJson<UserAggregate[] | null>(STORAGE_KEYS.users, null);
  const existingPortfolios = readJson<Portfolio[] | null>(STORAGE_KEYS.portfolios, null);
  const existingEvents = readJson<DomainEvent[] | null>(STORAGE_KEYS.events, null);
  const existingSession = readJson<AuthSession | null>(STORAGE_KEYS.session, null);

  if (existingUsers && existingUsers.length > 0 && existingPortfolios && existingEvents) {
    // Ensure session still points to a valid user
    const validSession =
      existingSession && existingUsers.some((u) => u.id === existingSession.userId)
        ? existingSession
        : null;
    if (!validSession && existingSession) {
      localStorage.removeItem(STORAGE_KEYS.session);
    }
    return {
      users: existingUsers,
      portfolios: existingPortfolios,
      events: existingEvents,
      session: validSession,
    };
  }

  const seed = await buildInitialSeed();
  writeJson(STORAGE_KEYS.users, seed.users);
  writeJson(STORAGE_KEYS.portfolios, seed.portfolios);
  writeJson(STORAGE_KEYS.events, seed.events);
  localStorage.removeItem(STORAGE_KEYS.session);

  return {
    users: seed.users,
    portfolios: seed.portfolios,
    events: seed.events,
    session: null,
  };
}

export function persistState(state: ElevateDataState): void {
  writeJson(STORAGE_KEYS.users, state.users);
  writeJson(STORAGE_KEYS.portfolios, state.portfolios);
  writeJson(STORAGE_KEYS.events, state.events);
  if (state.session) {
    writeJson(STORAGE_KEYS.session, state.session);
  } else {
    localStorage.removeItem(STORAGE_KEYS.session);
  }
}

export async function resetDemoData(): Promise<ElevateDataState> {
  const seed = await buildInitialSeed();
  const state: ElevateDataState = {
    users: seed.users,
    portfolios: seed.portfolios,
    events: seed.events,
    session: null,
  };
  persistState(state);
  return state;
}

/**
 * Mirrors ExposedUserRepository.confirmUniqueCredentials:
 * checks primary account emails, secondary contact emails, and usernames.
 */
export function confirmUniqueCredentials(
  users: UserAggregate[],
  credentials: UserCredentials,
  excludeUserId?: string,
): void {
  if (!isValidUsername(credentials.username)) {
    throw new UserDomainError(
      'ValidationError',
      'Username cannot be blank and must be 64 characters or fewer.',
    );
  }
  if (!isValidEmail(credentials.email)) {
    throw new UserDomainError('ValidationError', 'Please provide a valid email address.');
  }

  const targetEmail = credentials.email.trim().toLowerCase();
  const targetUsername = credentials.username.trim().toLowerCase();

  for (const user of users) {
    if (user.id === excludeUserId) continue;

    if (user.credentials.username.toLowerCase() === targetUsername) {
      throw new UserDomainError(
        'UsernameAlreadyExists',
        `User with username ${credentials.username} already exists.`,
      );
    }
    if (user.credentials.email.toLowerCase() === targetEmail) {
      throw new UserDomainError(
        'EmailAlreadyExists',
        `User with email ${credentials.email} already exists.`,
      );
    }
    if (user.profile.contactEmails.some((e) => e.toLowerCase() === targetEmail)) {
      throw new UserDomainError(
        'EmailAlreadyExists',
        `Email ${credentials.email} is already registered as a secondary contact email.`,
      );
    }
  }
}

function confirmUniqueIdentifiers(
  users: UserAggregate[],
  userId: string,
  saceNumber: string | null | undefined,
  persalNumber: string | null | undefined,
): void {
  if (saceNumber && saceNumber.trim().length > 0) {
    const cleanSace = saceNumber.trim();
    if (cleanSace.length > SACE_MAX_LENGTH) {
      throw new UserDomainError(
        'ValidationError',
        `SACE number cannot exceed ${SACE_MAX_LENGTH} characters.`,
      );
    }
    const conflict = users.find(
      (u) => u.id !== userId && u.profile.saceNumber?.trim() === cleanSace,
    );
    if (conflict) {
      throw new UserDomainError(
        'SaceAlreadyExists',
        `SACE number ${cleanSace} is already assigned to ${computeFullName(conflict)}.`,
      );
    }
  }

  if (persalNumber && persalNumber.trim().length > 0) {
    const cleanPersal = persalNumber.trim();
    if (cleanPersal.length > PERSAL_MAX_LENGTH) {
      throw new UserDomainError(
        'ValidationError',
        `PERSAL number cannot exceed ${PERSAL_MAX_LENGTH} characters.`,
      );
    }
    const conflict = users.find(
      (u) => u.id !== userId && u.profile.persalNumber?.trim() === cleanPersal,
    );
    if (conflict) {
      throw new UserDomainError(
        'PersalAlreadyExists',
        `PERSAL number ${cleanPersal} is already assigned to ${computeFullName(conflict)}.`,
      );
    }
  }
}

export async function authenticateUser(
  state: ElevateDataState,
  identifier: string,
  password: string,
): Promise<{ user: UserAggregate; session: AuthSession }> {
  const key = identifier.trim().toLowerCase();
  if (!key || !password) {
    throw new UserDomainError('Unauthorized', 'Please enter your username/email and password.');
  }

  const user = state.users.find(
    (u) =>
      u.credentials.username.toLowerCase() === key ||
      u.credentials.email.toLowerCase() === key,
  );

  // Constant-time-style password check even when user does not exist
  const salt = user?.meta.salt ?? 'elevate-dummy-salt-000000000000';
  const expected = user?.meta.passwordHash ?? '0'.repeat(64);
  const passwordMatches = await verifyPassword(password, salt, expected);

  if (!user || !passwordMatches) {
    throw new UserDomainError('Unauthorized', 'Invalid username or password.');
  }

  // Enforce UserStatus lifecycle rules from UserStatus.kt
  if (user.status === UserStatus.Locked) {
    throw new UserDomainError(
      'AccountLocked',
      'This account is locked. Sign-in is blocked until an administrator restores it.',
    );
  }
  if (user.status === UserStatus.Suspended) {
    throw new UserDomainError(
      'AccountSuspended',
      'This account is temporarily suspended from signing in.',
    );
  }
  if (user.status === UserStatus.Deleted) {
    throw new UserDomainError(
      'AccountDeleted',
      'This account is queued for permanent deletion and cannot sign in.',
    );
  }

  const session: AuthSession = {
    token: createSessionToken(user.id),
    userId: user.id,
    username: user.credentials.username,
    issuedAt: nowEpoch(),
    isRecoveryMode: user.status === UserStatus.Archived,
  };

  return { user, session };
}

export async function registerUser(
  state: ElevateDataState,
  req: SignupRequest,
): Promise<{ nextState: ElevateDataState; user: UserAggregate }> {
  const credentials: UserCredentials = {
    username: req.username.trim(),
    email: req.email.trim(),
  };
  confirmUniqueCredentials(state.users, credentials);

  if (req.password.length < 6) {
    throw new UserDomainError(
      'ValidationError',
      'Password must be at least 6 characters long.',
    );
  }

  const firstName = req.firstName?.trim() ?? '';
  if (firstName.length > FIRST_NAME_MAX_LENGTH) {
    throw new UserDomainError(
      'ValidationError',
      `First name cannot exceed ${FIRST_NAME_MAX_LENGTH} characters.`,
    );
  }
  const familyName = req.familyName?.trim() ?? '';
  if (familyName.length > FAMILY_NAME_MAX_LENGTH) {
    throw new UserDomainError(
      'ValidationError',
      `Family name cannot exceed ${FAMILY_NAME_MAX_LENGTH} characters.`,
    );
  }

  const ts = nowEpoch();
  const salt = generateSaltHex(16);
  const passwordHash = await hashPassword(req.password, salt);
  const id = generateUuidV7();

  const newUser: UserAggregate = {
    id,
    credentials,
    profile: {
      firstNames: firstName ? [firstName] : [credentials.username],
      familyName,
      dateOfBirth: Math.floor(Date.UTC(1990, 0, 1) / 1000),
      ethnicity: 'Other' as UserAggregate['profile']['ethnicity'],
      gender: 'Other' as UserAggregate['profile']['gender'],
      isDisabled: false,
      designation: req.designation ?? 'unspecified',
      saceNumber: null,
      persalNumber: null,
      jurisdiction: req.jurisdiction ?? { category: 'Unspecified' as EducationJurisdiction['category'], name: 'unspecified' },
      contactNumbers: [],
      contactEmails: [],
    },
    status: UserStatus.Active,
    meta: {
      passwordHash,
      salt,
      tsCreated: ts,
      tsUpdated: ts,
      updatePassword: false,
    },
  };

  const portfolio: Portfolio = {
    userId: id,
    certificates: [],
    badges: [],
  };

  const event = makeEvent(
    'UserRegistered',
    id,
    `Account ${credentials.username} registered`,
    credentials.email,
  );

  const nextState: ElevateDataState = {
    ...state,
    users: [newUser, ...state.users],
    portfolios: [portfolio, ...state.portfolios],
    events: [event, ...state.events],
  };

  return { nextState, user: newUser };
}

export async function requestPasswordReset(
  state: ElevateDataState,
  identifier: string,
  newPassword: string,
): Promise<{ nextState: ElevateDataState; matchedUsername: string }> {
  const key = identifier.trim().toLowerCase();
  const user = state.users.find(
    (u) =>
      u.credentials.email.toLowerCase() === key ||
      u.credentials.username.toLowerCase() === key,
  );

  if (!user) {
    throw new UserDomainError(
      'UserNotFound',
      'No account matches that email address or username.',
    );
  }
  if (newPassword.length < 6) {
    throw new UserDomainError(
      'ValidationError',
      'New password must be at least 6 characters long.',
    );
  }

  const salt = generateSaltHex(16);
  const passwordHash = await hashPassword(newPassword, salt);
  const ts = nowEpoch();

  const updatedUsers = state.users.map((u) =>
    u.id === user.id
      ? {
          ...u,
          meta: {
            ...u.meta,
            salt,
            passwordHash,
            tsUpdated: ts,
            updatePassword: false,
          },
        }
      : u,
  );

  const event = makeEvent(
    'UserPasswordUpdated',
    user.id,
    `Password reset completed for ${user.credentials.username}`,
  );

  return {
    nextState: {
      ...state,
      users: updatedUsers,
      events: [event, ...state.events],
    },
    matchedUsername: user.credentials.username,
  };
}

export function updateUserProfile(
  state: ElevateDataState,
  req: UpdateProfileRequest,
): ElevateDataState {
  const existing = state.users.find((u) => u.id === req.id);
  if (!existing) {
    throw new UserDomainError('UserNotFound', `User with ID ${req.id} not found.`);
  }

  // Exact business rule from UserService.kt line 100
  if (existing.status === UserStatus.Archived) {
    throw new UserDomainError(
      'ArchivedProfileLocked',
      "Cannot edit an archived user's profile. Restore the account to Active first.",
    );
  }

  const firstNames = req.firstNames
    ? req.firstNames.map((n) => n.trim()).filter((n) => n.length > 0)
    : existing.profile.firstNames;

  for (const fn of firstNames) {
    if (fn.length > FIRST_NAME_MAX_LENGTH) {
      throw new UserDomainError(
        'ValidationError',
        `Each first name must be ${FIRST_NAME_MAX_LENGTH} characters or fewer ("${fn}").`,
      );
    }
  }

  const familyName = req.familyName !== undefined ? req.familyName.trim() : existing.profile.familyName;
  if (familyName.length > FAMILY_NAME_MAX_LENGTH) {
    throw new UserDomainError(
      'ValidationError',
      `Family name cannot exceed ${FAMILY_NAME_MAX_LENGTH} characters.`,
    );
  }

  const jurisdiction = req.jurisdiction ?? existing.profile.jurisdiction;
  if (jurisdiction.name.length > JURISDICTION_MAX_LENGTH) {
    throw new UserDomainError(
      'ValidationError',
      `Jurisdiction name cannot exceed ${JURISDICTION_MAX_LENGTH} characters.`,
    );
  }

  const saceNumber =
    req.saceNumber !== undefined ? req.saceNumber?.trim() || null : existing.profile.saceNumber;
  const persalNumber =
    req.persalNumber !== undefined ? req.persalNumber?.trim() || null : existing.profile.persalNumber;
  confirmUniqueIdentifiers(state.users, existing.id, saceNumber, persalNumber);

  const contactNumbers = req.contactNumbers
    ? Array.from(new Set(req.contactNumbers.map((c) => c.trim()).filter((c) => c.length > 0)))
    : existing.profile.contactNumbers;

  for (const num of contactNumbers) {
    if (!isValidContactNumber(num)) {
      throw new UserDomainError(
        'ValidationError',
        `Invalid contact number "${num}". Use 10–15 digits with an optional leading '+'.`,
      );
    }
  }

  const contactEmails = req.contactEmails
    ? Array.from(new Set(req.contactEmails.map((e) => e.trim()).filter((e) => e.length > 0)))
    : existing.profile.contactEmails;

  for (const em of contactEmails) {
    if (!isValidEmail(em)) {
      throw new UserDomainError('ValidationError', `Invalid contact email "${em}".`);
    }
    const lower = em.toLowerCase();
    const conflict = state.users.find(
      (u) =>
        u.id !== existing.id &&
        (u.credentials.email.toLowerCase() === lower ||
          u.profile.contactEmails.some((ce) => ce.toLowerCase() === lower)),
    );
    if (conflict) {
      throw new UserDomainError(
        'EmailAlreadyExists',
        `Contact email ${em} is already associated with another account.`,
      );
    }
  }

  const addedContacts = contactNumbers.filter((c) => !existing.profile.contactNumbers.includes(c));
  const ts = nowEpoch();

  const updatedUser: UserAggregate = {
    ...existing,
    profile: {
      firstNames,
      familyName,
      dateOfBirth: req.dateOfBirth ?? existing.profile.dateOfBirth,
      ethnicity: req.ethnicity ?? existing.profile.ethnicity,
      gender: req.gender ?? existing.profile.gender,
      isDisabled: req.isDisabled ?? existing.profile.isDisabled,
      designation: req.designation ?? existing.profile.designation,
      saceNumber,
      persalNumber,
      jurisdiction,
      contactNumbers,
      contactEmails,
    },
    meta: {
      ...existing.meta,
      tsUpdated: ts,
    },
  };

  const newEvents: DomainEvent[] = [
    makeEvent(
      'UserProfileUpdated',
      existing.id,
      `Profile updated for ${computeFullName(updatedUser)}`,
      formatJurisdiction(updatedUser.profile.jurisdiction),
    ),
    ...addedContacts.map((contact) =>
      makeEvent(
        'UserContactAdded',
        existing.id,
        `Contact number added for ${computeFullName(updatedUser)}`,
        contact,
      ),
    ),
  ];

  return {
    ...state,
    users: state.users.map((u) => (u.id === existing.id ? updatedUser : u)),
    events: [...newEvents, ...state.events],
  };
}

export function updateUserCredentials(
  state: ElevateDataState,
  userId: string,
  credentials: UserCredentials,
  updatePasswordFlag?: boolean,
): ElevateDataState {
  const existing = state.users.find((u) => u.id === userId);
  if (!existing) {
    throw new UserDomainError('UserNotFound', `User with ID ${userId} not found.`);
  }

  const cleaned: UserCredentials = {
    username: credentials.username.trim(),
    email: credentials.email.trim(),
  };

  confirmUniqueCredentials(state.users, cleaned, userId);

  const ts = nowEpoch();
  const updatedUser: UserAggregate = {
    ...existing,
    credentials: cleaned,
    meta: {
      ...existing.meta,
      tsUpdated: ts,
      updatePassword:
        updatePasswordFlag !== undefined ? updatePasswordFlag : existing.meta.updatePassword,
    },
  };

  const nextSession =
    state.session && state.session.userId === userId
      ? { ...state.session, username: cleaned.username }
      : state.session;

  const event = makeEvent(
    'UserCredentialsUpdated',
    userId,
    `Credentials updated for ${cleaned.username}`,
    cleaned.email,
  );

  return {
    ...state,
    users: state.users.map((u) => (u.id === userId ? updatedUser : u)),
    session: nextSession,
    events: [event, ...state.events],
  };
}

export async function updateUserPassword(
  state: ElevateDataState,
  userId: string,
  newPassword: string,
): Promise<ElevateDataState> {
  const existing = state.users.find((u) => u.id === userId);
  if (!existing) {
    throw new UserDomainError('UserNotFound', `User with ID ${userId} not found.`);
  }
  if (newPassword.length < 6) {
    throw new UserDomainError(
      'ValidationError',
      'Password must be at least 6 characters long.',
    );
  }

  const salt = generateSaltHex(16);
  const passwordHash = await hashPassword(newPassword, salt);
  const ts = nowEpoch();

  const updatedUser: UserAggregate = {
    ...existing,
    meta: {
      ...existing.meta,
      salt,
      passwordHash,
      tsUpdated: ts,
      updatePassword: false,
    },
  };

  const event = makeEvent(
    'UserPasswordUpdated',
    userId,
    `Password updated for ${existing.credentials.username}`,
  );

  return {
    ...state,
    users: state.users.map((u) => (u.id === userId ? updatedUser : u)),
    events: [event, ...state.events],
  };
}

export function updateUserStatus(
  state: ElevateDataState,
  userId: string,
  status: UserStatus,
): ElevateDataState {
  const existing = state.users.find((u) => u.id === userId);
  if (!existing) {
    throw new UserDomainError('UserNotFound', `User with ID ${userId} not found.`);
  }
  if (existing.status === status) return state;

  const ts = nowEpoch();
  const updatedUser: UserAggregate = {
    ...existing,
    status,
    meta: {
      ...existing.meta,
      tsUpdated: ts,
    },
  };

  const nextSession =
    state.session && state.session.userId === userId
      ? {
          ...state.session,
          isRecoveryMode: status === UserStatus.Archived,
        }
      : state.session;

  const event = makeEvent(
    'UserStatusChanged',
    userId,
    `Account status changed from ${existing.status} to ${status} for ${existing.credentials.username}`,
  );

  return {
    ...state,
    users: state.users.map((u) => (u.id === userId ? updatedUser : u)),
    session: nextSession,
    events: [event, ...state.events],
  };
}

export function archiveUsersBulk(state: ElevateDataState, ids: string[]): {
  nextState: ElevateDataState;
  archivedCount: number;
} {
  const idSet = new Set(ids);
  if (idSet.size === 0) return { nextState: state, archivedCount: 0 };

  const ts = nowEpoch();
  let archivedCount = 0;

  const users = state.users.map((u) => {
    if (!idSet.has(u.id) || u.status === UserStatus.Archived) return u;
    archivedCount += 1;
    return {
      ...u,
      status: UserStatus.Archived,
      meta: { ...u.meta, tsUpdated: ts },
    };
  });

  if (archivedCount === 0) return { nextState: state, archivedCount: 0 };

  const event = makeEvent(
    'UsersArchived',
    ids[0],
    `Archived ${archivedCount} account${archivedCount === 1 ? '' : 's'}`,
    'Profiles locked until restored to Active',
  );

  const nextSession =
    state.session && idSet.has(state.session.userId)
      ? { ...state.session, isRecoveryMode: true }
      : state.session;

  return {
    nextState: {
      ...state,
      users,
      session: nextSession,
      events: [event, ...state.events],
    },
    archivedCount,
  };
}

/**
 * Mirrors ExposedUserRepository.hardDeleteArchived(before: Instant):
 * permanently deletes Archived accounts updated before cutoff epoch,
 * cascading removal of associated profiles and portfolios.
 */
export function hardDeleteArchivedBefore(
  state: ElevateDataState,
  beforeEpochSeconds: number,
): { nextState: ElevateDataState; deletedCount: number } {
  const toDelete = state.users.filter(
    (u) => u.status === UserStatus.Archived && u.meta.tsUpdated < beforeEpochSeconds,
  );
  if (toDelete.length === 0) {
    return { nextState: state, deletedCount: 0 };
  }

  const deleteIds = new Set(toDelete.map((u) => u.id));
  const users = state.users.filter((u) => !deleteIds.has(u.id));
  const portfolios = state.portfolios.filter((p) => !deleteIds.has(p.userId));
  const nextSession =
    state.session && deleteIds.has(state.session.userId) ? null : state.session;

  const event = makeEvent(
    'ArchivedUsersDeleted',
    toDelete[0].id,
    `Permanently deleted ${toDelete.length} archived account${toDelete.length === 1 ? '' : 's'}`,
    toDelete.map((u) => u.credentials.username).join(', '),
  );

  return {
    nextState: {
      ...state,
      users,
      portfolios,
      session: nextSession,
      events: [event, ...state.events],
    },
    deletedCount: toDelete.length,
  };
}

export function awardCertificate(
  state: ElevateDataState,
  userId: string,
  certCode: string,
): ElevateDataState {
  const user = state.users.find((u) => u.id === userId);
  if (!user) throw new UserDomainError('UserNotFound', `User with ID ${userId} not found.`);

  const cert = findCertificate(certCode);
  if (!cert) throw new UserDomainError('ValidationError', `Certificate ${certCode} not found.`);

  const existingPortfolio = state.portfolios.find((p) => p.userId === userId) ?? {
    userId,
    certificates: [],
    badges: [],
  };

  if (existingPortfolio.certificates.includes(certCode)) return state;

  const missingPrereqs = cert.prerequisites.filter(
    (pre) => !existingPortfolio.certificates.includes(pre),
  );
  if (missingPrereqs.length > 0) {
    throw new UserDomainError(
      'PrerequisiteNotMet',
      `Missing prerequisite certificate${missingPrereqs.length === 1 ? '' : 's'}: ${missingPrereqs.join(', ')}.`,
    );
  }

  const updatedPortfolio: Portfolio = {
    ...existingPortfolio,
    certificates: [...existingPortfolio.certificates, certCode],
  };

  const hasPortfolio = state.portfolios.some((p) => p.userId === userId);
  const portfolios = hasPortfolio
    ? state.portfolios.map((p) => (p.userId === userId ? updatedPortfolio : p))
    : [updatedPortfolio, ...state.portfolios];

  const event = makeEvent(
    'CertificateAwarded',
    userId,
    `Certificate ${cert.code} awarded to ${computeFullName(user)}`,
    cert.name,
  );

  return {
    ...state,
    portfolios,
    events: [event, ...state.events],
  };
}

export function revokeCertificate(
  state: ElevateDataState,
  userId: string,
  certCode: string,
): ElevateDataState {
  const user = state.users.find((u) => u.id === userId);
  if (!user) return state;

  const existingPortfolio = state.portfolios.find((p) => p.userId === userId);
  if (!existingPortfolio || !existingPortfolio.certificates.includes(certCode)) return state;

  const updatedPortfolio: Portfolio = {
    ...existingPortfolio,
    certificates: existingPortfolio.certificates.filter((c) => c !== certCode),
  };

  const event = makeEvent(
    'CertificateRevoked',
    userId,
    `Certificate ${certCode} revoked from ${computeFullName(user)}`,
  );

  return {
    ...state,
    portfolios: state.portfolios.map((p) => (p.userId === userId ? updatedPortfolio : p)),
    events: [event, ...state.events],
  };
}

export function awardBadge(
  state: ElevateDataState,
  userId: string,
  badgeName: string,
): ElevateDataState {
  const user = state.users.find((u) => u.id === userId);
  if (!user) throw new UserDomainError('UserNotFound', `User with ID ${userId} not found.`);

  const badge = findBadge(badgeName);
  if (!badge) throw new UserDomainError('ValidationError', `Badge "${badgeName}" not found.`);

  const existingPortfolio = state.portfolios.find((p) => p.userId === userId) ?? {
    userId,
    certificates: [],
    badges: [],
  };

  if (existingPortfolio.badges.includes(badgeName)) return state;

  const updatedPortfolio: Portfolio = {
    ...existingPortfolio,
    badges: [...existingPortfolio.badges, badgeName],
  };

  const hasPortfolio = state.portfolios.some((p) => p.userId === userId);
  const portfolios = hasPortfolio
    ? state.portfolios.map((p) => (p.userId === userId ? updatedPortfolio : p))
    : [updatedPortfolio, ...state.portfolios];

  const event = makeEvent(
    'BadgeAwarded',
    userId,
    `Badge ${badge.name} awarded to ${computeFullName(user)}`,
    badge.category,
  );

  return {
    ...state,
    portfolios,
    events: [event, ...state.events],
  };
}

export function revokeBadge(
  state: ElevateDataState,
  userId: string,
  badgeName: string,
): ElevateDataState {
  const user = state.users.find((u) => u.id === userId);
  if (!user) return state;

  const existingPortfolio = state.portfolios.find((p) => p.userId === userId);
  if (!existingPortfolio || !existingPortfolio.badges.includes(badgeName)) return state;

  const updatedPortfolio: Portfolio = {
    ...existingPortfolio,
    badges: existingPortfolio.badges.filter((b) => b !== badgeName),
  };

  const event = makeEvent(
    'BadgeRevoked',
    userId,
    `Badge ${badgeName} revoked from ${computeFullName(user)}`,
  );

  return {
    ...state,
    portfolios: state.portfolios.map((p) => (p.userId === userId ? updatedPortfolio : p)),
    events: [event, ...state.events],
  };
}
