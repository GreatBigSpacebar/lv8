import React, { useMemo, useState } from 'react';
import { Archive, Plus, Search, Trash2, X } from 'lucide-react';
import {
  DESIGNATION_OPTIONS,
  DesignationValue,
  ECDOE_DISTRICTS,
  EducationJurisdiction,
  JurisdictionCategory,
  UserStatus,
  computeFullName,
  formatDesignation,
  formatJurisdiction,
  getDistrictCode,
} from '../domain/types';
import {
  FAMILY_NAME_MAX_LENGTH,
  FIRST_NAME_MAX_LENGTH,
  USERNAME_MAX_LENGTH,
  dateInputToEpoch,
  formatEpochDate,
} from '../domain/validation';
import { useElevate } from '../context/ElevateContext';
import { StatusLabel } from './StatusLabel';

const PAGE_SIZE = 6;

const STATUS_FILTERS: { label: string; value: 'ALL' | UserStatus }[] = [
  { label: 'All', value: 'ALL' },
  { label: 'Active', value: UserStatus.Active },
  { label: 'Locked', value: UserStatus.Locked },
  { label: 'Suspended', value: UserStatus.Suspended },
  { label: 'Archived', value: UserStatus.Archived },
  { label: 'Deleted', value: UserStatus.Deleted },
];

export function DirectoryView() {
  const {
    users,
    getPortfolioForUser,
    openUserProfile,
    openUserPortfolio,
    archiveBulk,
    purgeArchivedBefore,
    createAccount,
  } = useElevate();

  const [query, setQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<'ALL' | UserStatus>('ALL');
  const [designationFilter, setDesignationFilter] = useState<'ALL' | DesignationValue>('ALL');
  const [jurisdictionFilter, setJurisdictionFilter] = useState<string>('ALL');
  const [page, setPage] = useState(0);
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());

  const [showCreateModal, setShowCreateModal] = useState(false);
  const [showPurgeModal, setShowPurgeModal] = useState(false);
  const [purgeDate, setPurgeDate] = useState(() => new Date().toISOString().slice(0, 10));

  // New account modal state
  const [newUsername, setNewUsername] = useState('');
  const [newEmail, setNewEmail] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [newFirstName, setNewFirstName] = useState('');
  const [newFamilyName, setNewFamilyName] = useState('');
  const [newDesignation, setNewDesignation] = useState<DesignationValue>('educator:doe');
  const [newJurisdiction, setNewJurisdiction] = useState<string>('Buffalo City Metropolitan');
  const [createError, setCreateError] = useState<string | null>(null);
  const [creating, setCreating] = useState(false);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return users.filter((u) => {
      if (statusFilter !== 'ALL' && u.status !== statusFilter) return false;
      if (designationFilter !== 'ALL' && u.profile.designation !== designationFilter) return false;
      if (
        jurisdictionFilter !== 'ALL' &&
        formatJurisdiction(u.profile.jurisdiction) !== jurisdictionFilter
      ) {
        return false;
      }
      if (!q) return true;
      return (
        computeFullName(u).toLowerCase().includes(q) ||
        u.credentials.username.toLowerCase().includes(q) ||
        u.credentials.email.toLowerCase().includes(q) ||
        (u.profile.saceNumber?.toLowerCase().includes(q) ?? false) ||
        (u.profile.persalNumber?.toLowerCase().includes(q) ?? false)
      );
    });
  }, [users, query, statusFilter, designationFilter, jurisdictionFilter]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages - 1);
  const paginated = filtered.slice(safePage * PAGE_SIZE, safePage * PAGE_SIZE + PAGE_SIZE);

  const jurisdictionOptions = useMemo(() => {
    const set = new Set<string>(['Head Office', ...ECDOE_DISTRICTS.map((d) => d.name)]);
    users.forEach((u) => set.add(formatJurisdiction(u.profile.jurisdiction)));
    return Array.from(set).sort();
  }, [users]);

  const archivedCount = useMemo(
    () => users.filter((u) => u.status === UserStatus.Archived).length,
    [users],
  );

  function toggleRow(id: string) {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }

  function toggleAllVisible() {
    const allVisibleSelected = paginated.length > 0 && paginated.every((u) => selectedIds.has(u.id));
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (allVisibleSelected) {
        paginated.forEach((u) => next.delete(u.id));
      } else {
        paginated.forEach((u) => next.add(u.id));
      }
      return next;
    });
  }

  function handleArchiveSelected() {
    if (selectedIds.size === 0) return;
    archiveBulk(Array.from(selectedIds));
    setSelectedIds(new Set());
  }

  function handlePurgeSubmit(e: React.FormEvent) {
    e.preventDefault();
    const cutoffEpoch = dateInputToEpoch(purgeDate) + 86400; // inclusive through end of chosen day
    purgeArchivedBefore(cutoffEpoch);
    setShowPurgeModal(false);
    setSelectedIds(new Set());
  }

  async function handleCreateSubmit(e: React.FormEvent) {
    e.preventDefault();
    setCreateError(null);
    setCreating(true);
    try {
      const jurisdiction: EducationJurisdiction =
        newJurisdiction === 'Head Office'
          ? { category: JurisdictionCategory.HeadOffice, name: 'Head Office' }
          : newJurisdiction === 'unspecified'
            ? { category: JurisdictionCategory.Unspecified, name: 'unspecified' }
            : { category: JurisdictionCategory.District, name: newJurisdiction };

      await createAccount({
        username: newUsername,
        email: newEmail,
        password: newPassword,
        firstName: newFirstName,
        familyName: newFamilyName,
        designation: newDesignation,
        jurisdiction,
      });
      setShowCreateModal(false);
      setNewUsername('');
      setNewEmail('');
      setNewPassword('');
      setNewFirstName('');
      setNewFamilyName('');
    } catch (err) {
      setCreateError(err instanceof Error ? err.message : 'Unable to create account.');
    } finally {
      setCreating(false);
    }
  }

  const allVisibleSelected = paginated.length > 0 && paginated.every((u) => selectedIds.has(u.id));

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-5 border-b border-[#E2E8F0]">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-[#0F172A]">Personnel directory</h1>
          <p className="text-sm text-[#475569] mt-1 tabular-nums">
            {users.length} total accounts
            <span className="mx-1.5" aria-hidden="true">·</span>
            {archivedCount} archived
          </p>
        </div>
        <div className="flex items-center gap-2.5 flex-wrap">
          <button
            type="button"
            onClick={() => setShowPurgeModal(true)}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 text-sm font-medium text-[#475569] bg-white border border-[#E2E8F0] hover:bg-[#F8FAFC] hover:text-[#B91C1C] rounded-md transition-colors whitespace-nowrap shrink-0"
          >
            <Trash2 className="w-4 h-4" />
            <span>Purge archived</span>
          </button>
          <button
            type="button"
            onClick={() => {
              setCreateError(null);
              setShowCreateModal(true);
            }}
            className="inline-flex items-center gap-1.5 px-4 py-2 text-sm font-medium text-white bg-[#0F4C5C] hover:bg-[#0B3A47] rounded-md transition-colors whitespace-nowrap shrink-0"
          >
            <Plus className="w-4 h-4" />
            <span>New account</span>
          </button>
        </div>
      </div>

      {/* Filters toolbar */}
      <div className="space-y-3">
        <div className="flex flex-col md:flex-row gap-3">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-[#64748B] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
            <input
              type="search"
              value={query}
              onChange={(e) => {
                setQuery(e.target.value);
                setPage(0);
              }}
              placeholder="Search name, username, email, SACE, or PERSAL..."
              className="w-full pl-9 pr-3.5 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] placeholder:text-[#94A3B8] focus:border-[#0F4C5C] focus:outline-none"
            />
          </div>

          <select
            aria-label="Filter by designation"
            value={designationFilter}
            onChange={(e) => {
              setDesignationFilter(e.target.value as 'ALL' | DesignationValue);
              setPage(0);
            }}
            className="px-3 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
          >
            <option value="ALL">All designations</option>
            {DESIGNATION_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>

          <select
            aria-label="Filter by jurisdiction"
            value={jurisdictionFilter}
            onChange={(e) => {
              setJurisdictionFilter(e.target.value);
              setPage(0);
            }}
            className="px-3 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none max-w-full sm:max-w-[230px]"
          >
            <option value="ALL">All jurisdictions</option>
            {jurisdictionOptions.map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </div>

        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          {/* Interactive status filter segmented bar */}
          <div className="inline-flex items-center gap-1 p-1 bg-[#E9ECF1] rounded-md overflow-x-auto max-w-full">
            {STATUS_FILTERS.map((f) => {
              const active = statusFilter === f.value;
              return (
                <button
                  key={f.value}
                  type="button"
                  onClick={() => {
                    setStatusFilter(f.value);
                    setPage(0);
                  }}
                  className={`px-3 py-1.5 text-xs font-medium rounded whitespace-nowrap shrink-0 transition-colors ${
                    active
                      ? 'bg-white text-[#0F172A] shadow-xs'
                      : 'text-[#475569] hover:text-[#0F172A]'
                  }`}
                >
                  {f.label}
                </button>
              );
            })}
          </div>

          {selectedIds.size > 0 && (
            <button
              type="button"
              onClick={handleArchiveSelected}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 text-xs font-medium text-[#0F172A] bg-white border border-[#CBD5E1] hover:bg-[#F8FAFC] rounded-md whitespace-nowrap shrink-0"
            >
              <Archive className="w-3.5 h-3.5" />
              <span className="tabular-nums">Archive selected ({selectedIds.size})</span>
            </button>
          )}
        </div>
      </div>

      {/* Data table */}
      <div className="bg-white border border-[#E2E8F0] rounded-lg overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="border-b border-[#E2E8F0] bg-[#F8FAFC] text-xs font-medium text-[#475569]">
                <th className="w-10 px-4 py-3">
                  <input
                    type="checkbox"
                    aria-label="Select all visible accounts"
                    checked={allVisibleSelected}
                    onChange={toggleAllVisible}
                    className="rounded border-[#CBD5E1] text-[#0F4C5C] focus:ring-[#0F4C5C]"
                  />
                </th>
                <th className="px-4 py-3">Personnel</th>
                <th className="px-4 py-3">Designation</th>
                <th className="px-4 py-3">Jurisdiction</th>
                <th className="px-4 py-3">SACE / PERSAL</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Portfolio</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#E2E8F0] text-sm">
              {paginated.length === 0 ? (
                <tr>
                  <td colSpan={8} className="px-4 py-12 text-center text-[#64748B]">
                    No accounts match the current filters.
                  </td>
                </tr>
              ) : (
                paginated.map((user) => {
                  const portfolio = getPortfolioForUser(user.id);
                  return (
                    <tr
                      key={user.id}
                      className="hover:bg-[#F8FAFC] transition-colors"
                    >
                      <td className="px-4 py-3 align-middle">
                        <input
                          type="checkbox"
                          aria-label={`Select ${computeFullName(user)}`}
                          checked={selectedIds.has(user.id)}
                          onChange={() => toggleRow(user.id)}
                          className="rounded border-[#CBD5E1] text-[#0F4C5C] focus:ring-[#0F4C5C]"
                        />
                      </td>
                      <td className="px-4 py-3 align-middle">
                        <div className="font-medium text-[#0F172A] whitespace-nowrap">
                          {computeFullName(user)}
                        </div>
                        <div className="text-xs text-[#64748B] whitespace-nowrap">
                          <span className="font-mono">{user.credentials.username}</span>
                          <span className="mx-1.5" aria-hidden="true">·</span>
                          <span>{user.credentials.email}</span>
                        </div>
                      </td>
                      <td className="px-4 py-3 align-middle text-[#0F172A] whitespace-nowrap">
                        {formatDesignation(user.profile.designation)}
                      </td>
                      <td className="px-4 py-3 align-middle whitespace-nowrap">
                        <span className="text-[#0F172A]">
                          {formatJurisdiction(user.profile.jurisdiction)}
                        </span>
                        <span className="ml-1.5 font-mono text-xs text-[#64748B]">
                          {getDistrictCode(user.profile.jurisdiction)}
                        </span>
                      </td>
                      <td className="px-4 py-3 align-middle font-mono text-xs text-[#475569] tabular-nums whitespace-nowrap">
                        <div>{user.profile.saceNumber ?? '—'}</div>
                        <div className="text-[#94A3B8]">{user.profile.persalNumber ?? '—'}</div>
                      </td>
                      <td className="px-4 py-3 align-middle">
                        <StatusLabel status={user.status} />
                      </td>
                      <td className="px-4 py-3 align-middle text-right text-xs text-[#475569] tabular-nums whitespace-nowrap">
                        {portfolio.certificates.length} cert · {portfolio.badges.length} badge
                      </td>
                      <td className="px-4 py-3 align-middle text-right whitespace-nowrap">
                        <div className="inline-flex items-center gap-3">
                          <button
                            type="button"
                            onClick={() => openUserProfile(user.id)}
                            className="text-xs font-medium text-[#0F4C5C] hover:underline"
                          >
                            Profile
                          </button>
                          <button
                            type="button"
                            onClick={() => openUserPortfolio(user.id)}
                            className="text-xs font-medium text-[#475569] hover:text-[#0F172A] hover:underline"
                          >
                            Portfolio
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination footer */}
        <div className="px-4 py-3 border-t border-[#E2E8F0] flex items-center justify-between text-xs text-[#475569]">
          <span className="tabular-nums">
            Showing {filtered.length === 0 ? 0 : safePage * PAGE_SIZE + 1}–
            {Math.min((safePage + 1) * PAGE_SIZE, filtered.length)} of {filtered.length}
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={safePage === 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="px-3 py-1.5 border border-[#E2E8F0] rounded bg-white hover:bg-[#F8FAFC] disabled:opacity-40 whitespace-nowrap"
            >
              Previous
            </button>
            <span className="tabular-nums px-1">
              {safePage + 1} / {totalPages}
            </span>
            <button
              type="button"
              disabled={safePage >= totalPages - 1}
              onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
              className="px-3 py-1.5 border border-[#E2E8F0] rounded bg-white hover:bg-[#F8FAFC] disabled:opacity-40 whitespace-nowrap"
            >
              Next
            </button>
          </div>
        </div>
      </div>

      {/* Create account modal */}
      {showCreateModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-[#0F172A]/50 px-4 py-8 overflow-y-auto"
          role="dialog"
          aria-modal="true"
        >
          <div className="w-full max-w-lg bg-white border border-[#E2E8F0] rounded-lg p-6">
            <div className="flex items-center justify-between pb-4 border-b border-[#E2E8F0]">
              <h2 className="text-lg font-semibold text-[#0F172A]">Create personnel account</h2>
              <button
                type="button"
                aria-label="Close modal"
                onClick={() => setShowCreateModal(false)}
                className="text-[#64748B] hover:text-[#0F172A]"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            {createError && (
              <div
                role="alert"
                className="mt-4 px-3.5 py-2.5 text-sm text-[#B91C1C] bg-[#FEF2F2] border border-[#FECACA] rounded-md"
              >
                {createError}
              </div>
            )}

            <form onSubmit={handleCreateSubmit} className="mt-5 space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                <div>
                  <label className="block text-sm font-medium text-[#0F172A] mb-1">First name</label>
                  <input
                    type="text"
                    required
                    maxLength={FIRST_NAME_MAX_LENGTH}
                    value={newFirstName}
                    onChange={(e) => setNewFirstName(e.target.value)}
                    className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-[#0F172A] mb-1">Family name</label>
                  <input
                    type="text"
                    required
                    maxLength={FAMILY_NAME_MAX_LENGTH}
                    value={newFamilyName}
                    onChange={(e) => setNewFamilyName(e.target.value)}
                    className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                <div>
                  <label className="block text-sm font-medium text-[#0F172A] mb-1">Username</label>
                  <input
                    type="text"
                    required
                    maxLength={USERNAME_MAX_LENGTH}
                    value={newUsername}
                    onChange={(e) => setNewUsername(e.target.value)}
                    className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-[#0F172A] mb-1">Primary email</label>
                  <input
                    type="email"
                    required
                    value={newEmail}
                    onChange={(e) => setNewEmail(e.target.value)}
                    className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                <div>
                  <label className="block text-sm font-medium text-[#0F172A] mb-1">Designation</label>
                  <select
                    value={newDesignation}
                    onChange={(e) => setNewDesignation(e.target.value as DesignationValue)}
                    className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
                  >
                    {DESIGNATION_OPTIONS.map((opt) => (
                      <option key={opt.value} value={opt.value}>
                        {opt.label}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-sm font-medium text-[#0F172A] mb-1">Jurisdiction</label>
                  <select
                    value={newJurisdiction}
                    onChange={(e) => setNewJurisdiction(e.target.value)}
                    className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
                  >
                    <option value="Head Office">Head Office</option>
                    {ECDOE_DISTRICTS.map((d) => (
                      <option key={d.code} value={d.name}>
                        {d.name}
                      </option>
                    ))}
                    <option value="unspecified">Unspecified</option>
                  </select>
                </div>
              </div>

              <div>
                <label className="block text-sm font-medium text-[#0F172A] mb-1">Temporary password</label>
                <input
                  type="password"
                  required
                  minLength={6}
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>

              <div className="flex items-center justify-end gap-3 pt-3 border-t border-[#E2E8F0]">
                <button
                  type="button"
                  onClick={() => setShowCreateModal(false)}
                  className="px-4 py-2 text-sm font-medium text-[#475569] hover:text-[#0F172A]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={creating}
                  className="px-4 py-2 text-sm font-medium text-white bg-[#0F4C5C] hover:bg-[#0B3A47] disabled:opacity-60 rounded-md"
                >
                  {creating ? 'Creating...' : 'Create account'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Purge archived modal */}
      {showPurgeModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-[#0F172A]/50 px-4"
          role="dialog"
          aria-modal="true"
        >
          <div className="w-full max-w-md bg-white border border-[#E2E8F0] rounded-lg p-6">
            <div className="flex items-center justify-between pb-4 border-b border-[#E2E8F0]">
              <h2 className="text-lg font-semibold text-[#0F172A]">Purge archived accounts</h2>
              <button
                type="button"
                aria-label="Close modal"
                onClick={() => setShowPurgeModal(false)}
                className="text-[#64748B] hover:text-[#0F172A]"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <p className="mt-4 text-sm text-[#475569]">
              Permanently delete all accounts with status <strong className="text-[#0F172A]">Archived</strong>{' '}
              whose last update timestamp is earlier than the cutoff date. Associated profiles and
              portfolios are removed in cascade.
            </p>
            <div className="mt-4 text-xs text-[#64748B] space-y-1">
              {users
                .filter((u) => u.status === UserStatus.Archived)
                .map((u) => (
                  <div key={u.id} className="flex justify-between tabular-nums">
                    <span className="font-mono text-[#0F172A]">{u.credentials.username}</span>
                    <span>Last updated {formatEpochDate(u.meta.tsUpdated)}</span>
                  </div>
                ))}
              {archivedCount === 0 && <p>There are currently no archived accounts.</p>}
            </div>

            <form onSubmit={handlePurgeSubmit} className="mt-5 space-y-4">
              <div>
                <label className="block text-sm font-medium text-[#0F172A] mb-1">
                  Cutoff date
                </label>
                <input
                  type="date"
                  required
                  value={purgeDate}
                  onChange={(e) => setPurgeDate(e.target.value)}
                  className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>
              <div className="flex items-center justify-end gap-3 pt-2">
                <button
                  type="button"
                  onClick={() => setShowPurgeModal(false)}
                  className="px-4 py-2 text-sm font-medium text-[#475569] hover:text-[#0F172A]"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 text-sm font-medium text-white bg-[#B91C1C] hover:bg-[#991B1B] rounded-md"
                >
                  Delete archived
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
