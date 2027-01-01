import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import {
  AuthSession,
  DomainEvent,
  Portfolio,
  SignupRequest,
  UpdateProfileRequest,
  UserAggregate,
  UserCredentials,
  UserStatus,
} from '../domain/types';
import {
  ElevateDataState,
  archiveUsersBulk,
  authenticateUser,
  awardBadge,
  awardCertificate,
  hardDeleteArchivedBefore,
  loadOrSeedStore,
  persistState,
  registerUser,
  requestPasswordReset,
  resetDemoData,
  revokeBadge,
  revokeCertificate,
  updateUserCredentials,
  updateUserPassword,
  updateUserProfile,
  updateUserStatus,
} from '../services/repository';

export type NavSection = 'overview' | 'directory' | 'profile' | 'portfolio' | 'activity';

interface ToastMessage {
  id: number;
  kind: 'success' | 'error' | 'info';
  text: string;
}

interface ElevateContextValue {
  ready: boolean;
  users: UserAggregate[];
  portfolios: Portfolio[];
  events: DomainEvent[];
  session: AuthSession | null;
  currentUser: UserAggregate | null;
  activeSection: NavSection;
  selectedUserId: string | null;
  toast: ToastMessage | null;
  setActiveSection: (section: NavSection) => void;
  openUserProfile: (userId: string) => void;
  openUserPortfolio: (userId: string) => void;
  clearToast: () => void;
  notify: (kind: ToastMessage['kind'], text: string) => void;
  signIn: (identifier: string, password: string) => Promise<void>;
  signUp: (req: SignupRequest) => Promise<UserAggregate>;
  signOut: () => void;
  resetPassword: (identifier: string, newPassword: string) => Promise<void>;
  saveProfile: (req: UpdateProfileRequest) => void;
  saveCredentials: (userId: string, credentials: UserCredentials, updatePasswordFlag?: boolean) => void;
  changePassword: (userId: string, newPassword: string) => Promise<void>;
  changeStatus: (userId: string, status: UserStatus) => void;
  archiveBulk: (ids: string[]) => number;
  purgeArchivedBefore: (beforeEpochSeconds: number) => number;
  grantCertificate: (userId: string, certCode: string) => void;
  removeCertificate: (userId: string, certCode: string) => void;
  grantBadge: (userId: string, badgeName: string) => void;
  removeBadge: (userId: string, badgeName: string) => void;
  createAccount: (req: SignupRequest) => Promise<UserAggregate>;
  resetWorkspaceData: () => Promise<void>;
  getPortfolioForUser: (userId: string) => Portfolio;
}

const ElevateContext = createContext<ElevateContextValue | null>(null);

export function ElevateProvider({ children }: { children: React.ReactNode }) {
  const [ready, setReady] = useState(false);
  const [state, setState] = useState<ElevateDataState>({
    users: [],
    portfolios: [],
    events: [],
    session: null,
  });
  const [activeSection, setActiveSection] = useState<NavSection>('overview');
  const [selectedUserId, setSelectedUserId] = useState<string | null>(null);
  const [toast, setToast] = useState<ToastMessage | null>(null);

  useEffect(() => {
    let mounted = true;
    loadOrSeedStore().then((initial) => {
      if (!mounted) return;
      setState(initial);
      if (initial.session) {
        setSelectedUserId(initial.session.userId);
      }
      setReady(true);
    });
    return () => {
      mounted = false;
    };
  }, []);

  const commit = useCallback((next: ElevateDataState) => {
    persistState(next);
    setState(next);
  }, []);

  const notify = useCallback((kind: ToastMessage['kind'], text: string) => {
    const id = Date.now();
    setToast({ id, kind, text });
    window.setTimeout(() => {
      setToast((prev) => (prev?.id === id ? null : prev));
    }, 4200);
  }, []);

  const clearToast = useCallback(() => setToast(null), []);

  const currentUser = useMemo(() => {
    if (!state.session) return null;
    return state.users.find((u) => u.id === state.session?.userId) ?? null;
  }, [state.session, state.users]);

  const signIn = useCallback(
    async (identifier: string, password: string) => {
      const { user, session } = await authenticateUser(state, identifier, password);
      const next: ElevateDataState = { ...state, session };
      commit(next);
      setSelectedUserId(user.id);
      setActiveSection('overview');
      if (session.isRecoveryMode) {
        notify('info', 'Signed in in recovery mode. This archived account is read-only.');
      } else {
        notify('success', `Welcome back, ${user.credentials.username}.`);
      }
    },
    [state, commit, notify],
  );

  const signUp = useCallback(
    async (req: SignupRequest) => {
      const { nextState, user } = await registerUser(state, req);
      const session: AuthSession = {
        token: `reg-${Date.now()}`,
        userId: user.id,
        username: user.credentials.username,
        issuedAt: Math.floor(Date.now() / 1000),
        isRecoveryMode: false,
      };
      commit({ ...nextState, session });
      setSelectedUserId(user.id);
      setActiveSection('profile');
      notify('success', `Account ${user.credentials.username} created.`);
      return user;
    },
    [state, commit, notify],
  );

  const createAccount = useCallback(
    async (req: SignupRequest) => {
      const { nextState, user } = await registerUser(state, req);
      commit(nextState);
      notify('success', `Created account ${user.credentials.username}.`);
      return user;
    },
    [state, commit, notify],
  );

  const signOut = useCallback(() => {
    commit({ ...state, session: null });
    setSelectedUserId(null);
    setActiveSection('overview');
    notify('info', 'You have signed out.');
  }, [state, commit, notify]);

  const resetPassword = useCallback(
    async (identifier: string, newPassword: string) => {
      const { nextState, matchedUsername } = await requestPasswordReset(
        state,
        identifier,
        newPassword,
      );
      commit(nextState);
      notify('success', `Password updated for ${matchedUsername}. You can now sign in.`);
    },
    [state, commit, notify],
  );

  const saveProfile = useCallback(
    (req: UpdateProfileRequest) => {
      const next = updateUserProfile(state, req);
      commit(next);
      notify('success', 'Profile changes saved.');
    },
    [state, commit, notify],
  );

  const saveCredentials = useCallback(
    (userId: string, credentials: UserCredentials, updatePasswordFlag?: boolean) => {
      const next = updateUserCredentials(state, userId, credentials, updatePasswordFlag);
      commit(next);
      notify('success', 'Account credentials updated.');
    },
    [state, commit, notify],
  );

  const changePassword = useCallback(
    async (userId: string, newPassword: string) => {
      const next = await updateUserPassword(state, userId, newPassword);
      commit(next);
      notify('success', 'Password updated.');
    },
    [state, commit, notify],
  );

  const changeStatus = useCallback(
    (userId: string, status: UserStatus) => {
      const next = updateUserStatus(state, userId, status);
      commit(next);
      notify('success', `Account status updated to ${status}.`);
    },
    [state, commit, notify],
  );

  const archiveBulk = useCallback(
    (ids: string[]) => {
      const { nextState, archivedCount } = archiveUsersBulk(state, ids);
      if (archivedCount > 0) {
        commit(nextState);
        notify('success', `Archived ${archivedCount} account${archivedCount === 1 ? '' : 's'}.`);
      }
      return archivedCount;
    },
    [state, commit, notify],
  );

  const purgeArchivedBefore = useCallback(
    (beforeEpochSeconds: number) => {
      const { nextState, deletedCount } = hardDeleteArchivedBefore(state, beforeEpochSeconds);
      if (deletedCount > 0) {
        commit(nextState);
        notify(
          'success',
          `Permanently deleted ${deletedCount} archived account${deletedCount === 1 ? '' : 's'}.`,
        );
      } else {
        notify('info', 'No archived accounts were modified before that date.');
      }
      return deletedCount;
    },
    [state, commit, notify],
  );

  const grantCertificate = useCallback(
    (userId: string, certCode: string) => {
      const next = awardCertificate(state, userId, certCode);
      commit(next);
      notify('success', `Certificate ${certCode} awarded.`);
    },
    [state, commit, notify],
  );

  const removeCertificate = useCallback(
    (userId: string, certCode: string) => {
      const next = revokeCertificate(state, userId, certCode);
      commit(next);
      notify('info', `Certificate ${certCode} revoked.`);
    },
    [state, commit, notify],
  );

  const grantBadge = useCallback(
    (userId: string, badgeName: string) => {
      const next = awardBadge(state, userId, badgeName);
      commit(next);
      notify('success', `Badge "${badgeName}" awarded.`);
    },
    [state, commit, notify],
  );

  const removeBadge = useCallback(
    (userId: string, badgeName: string) => {
      const next = revokeBadge(state, userId, badgeName);
      commit(next);
      notify('info', `Badge "${badgeName}" revoked.`);
    },
    [state, commit, notify],
  );

  const openUserProfile = useCallback((userId: string) => {
    setSelectedUserId(userId);
    setActiveSection('profile');
  }, []);

  const openUserPortfolio = useCallback((userId: string) => {
    setSelectedUserId(userId);
    setActiveSection('portfolio');
  }, []);

  const resetWorkspaceData = useCallback(async () => {
    const fresh = await resetDemoData();
    setState(fresh);
    setSelectedUserId(null);
    setActiveSection('overview');
    notify('info', 'Workspace reset to initial ECDOE seed records.');
  }, [notify]);

  const getPortfolioForUser = useCallback(
    (userId: string): Portfolio => {
      return (
        state.portfolios.find((p) => p.userId === userId) ?? {
          userId,
          certificates: [],
          badges: [],
        }
      );
    },
    [state.portfolios],
  );

  const value: ElevateContextValue = {
    ready,
    users: state.users,
    portfolios: state.portfolios,
    events: state.events,
    session: state.session,
    currentUser,
    activeSection,
    selectedUserId,
    toast,
    setActiveSection,
    openUserProfile,
    openUserPortfolio,
    clearToast,
    notify,
    signIn,
    signUp,
    signOut,
    resetPassword,
    saveProfile,
    saveCredentials,
    changePassword,
    changeStatus,
    archiveBulk,
    purgeArchivedBefore,
    grantCertificate,
    removeCertificate,
    grantBadge,
    removeBadge,
    createAccount,
    resetWorkspaceData,
    getPortfolioForUser,
  };

  return <ElevateContext.Provider value={value}>{children}</ElevateContext.Provider>;
}

export function useElevate(): ElevateContextValue {
  const ctx = useContext(ElevateContext);
  if (!ctx) throw new Error('useElevate must be used inside ElevateProvider');
  return ctx;
}
