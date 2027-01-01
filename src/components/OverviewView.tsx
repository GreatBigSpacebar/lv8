import React, { useMemo } from 'react';
import { ArrowRight } from 'lucide-react';
import {
  UserStatus,
  computeFirstName,
  computeFullName,
  formatDesignation,
  formatJurisdiction,
} from '../domain/types';
import { formatEpochDate, formatEpochDateTime } from '../domain/validation';
import { CERTIFICATE_CATALOG, BADGE_CATALOG } from '../domain/catalog';
import { useElevate } from '../context/ElevateContext';
import { StatusLabel } from './StatusLabel';

export function OverviewView() {
  const {
    currentUser,
    users,
    events,
    getPortfolioForUser,
    openUserProfile,
    openUserPortfolio,
    setActiveSection,
  } = useElevate();

  const counts = useMemo(() => {
    const active = users.filter((u) => u.status === UserStatus.Active).length;
    const locked = users.filter((u) => u.status === UserStatus.Locked).length;
    const suspended = users.filter((u) => u.status === UserStatus.Suspended).length;
    const archived = users.filter((u) => u.status === UserStatus.Archived).length;
    return { total: users.length, active, locked, suspended, archived };
  }, [users]);

  const districtSummary = useMemo(() => {
    const map = new Map<string, number>();
    for (const u of users) {
      const key = formatJurisdiction(u.profile.jurisdiction);
      map.set(key, (map.get(key) ?? 0) + 1);
    }
    return Array.from(map.entries()).sort((a, b) => b[1] - a[1]);
  }, [users]);

  if (!currentUser) return null;

  const portfolio = getPortfolioForUser(currentUser.id);
  const recentEvents = events.slice(0, 6);

  return (
    <div className="space-y-8">
      {/* Greeting header */}
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-6 border-b border-[#E2E8F0]">
        <div>
          <p className="text-xs text-[#64748B] mb-1">
            {formatDesignation(currentUser.profile.designation)}
            <span className="mx-1.5" aria-hidden="true">·</span>
            {formatJurisdiction(currentUser.profile.jurisdiction)}
          </p>
          <h1 className="text-2xl sm:text-3xl font-semibold tracking-tight text-[#0F172A]">
            Hello, {computeFirstName(currentUser)}
          </h1>
        </div>
        <div className="flex items-center gap-3">
          <StatusLabel status={currentUser.status} />
          <button
            type="button"
            onClick={() => openUserProfile(currentUser.id)}
            className="px-4 py-2 text-sm font-medium text-[#0F172A] bg-white border border-[#E2E8F0] hover:bg-[#F8FAFC] rounded-md whitespace-nowrap shrink-0 transition-colors"
          >
            Edit profile
          </button>
          <button
            type="button"
            onClick={() => openUserPortfolio(currentUser.id)}
            className="px-4 py-2 text-sm font-medium text-white bg-[#0F4C5C] hover:bg-[#0B3A47] rounded-md whitespace-nowrap shrink-0 transition-colors"
          >
            View portfolio
          </button>
        </div>
      </div>

      {/* Key metrics strip */}
      <div className="grid grid-cols-2 lg:grid-cols-4 border border-[#E2E8F0] rounded-lg bg-white divide-y lg:divide-y-0 lg:divide-x divide-[#E2E8F0]">
        <div className="p-5">
          <p className="text-xs text-[#64748B]">Total accounts</p>
          <p className="text-2xl font-semibold text-[#0F172A] mt-1 tabular-nums">{counts.total}</p>
          <p className="text-xs text-[#475569] mt-1 tabular-nums">
            {counts.active} active
          </p>
        </div>
        <div className="p-5">
          <p className="text-xs text-[#64748B]">Restricted & archived</p>
          <p className="text-2xl font-semibold text-[#0F172A] mt-1 tabular-nums">
            {counts.locked + counts.suspended + counts.archived}
          </p>
          <p className="text-xs text-[#475569] mt-1 tabular-nums">
            {counts.locked} locked · {counts.suspended} suspended · {counts.archived} archived
          </p>
        </div>
        <div className="p-5">
          <p className="text-xs text-[#64748B]">Your certificates</p>
          <p className="text-2xl font-semibold text-[#0F172A] mt-1 tabular-nums">
            {portfolio.certificates.length}
            <span className="text-sm font-normal text-[#64748B]"> / {CERTIFICATE_CATALOG.length}</span>
          </p>
          <p className="text-xs text-[#475569] mt-1">Completed pathways</p>
        </div>
        <div className="p-5">
          <p className="text-xs text-[#64748B]">Your badges</p>
          <p className="text-2xl font-semibold text-[#0F172A] mt-1 tabular-nums">
            {portfolio.badges.length}
            <span className="text-sm font-normal text-[#64748B]"> / {BADGE_CATALOG.length}</span>
          </p>
          <p className="text-xs text-[#475569] mt-1">Verified recognitions</p>
        </div>
      </div>

      {/* Main content split */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-8">
        {/* Account identity summary */}
        <section className="lg:col-span-7 space-y-6">
          <div className="bg-white border border-[#E2E8F0] rounded-lg overflow-hidden">
            <div className="px-5 py-4 border-b border-[#E2E8F0] flex items-center justify-between gap-4">
              <h2 className="text-base font-semibold text-[#0F172A]">Your account record</h2>
              <button
                type="button"
                onClick={() => openUserProfile(currentUser.id)}
                className="inline-flex items-center gap-1 text-xs font-medium text-[#0F4C5C] hover:underline whitespace-nowrap shrink-0"
              >
                <span>Manage</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </button>
            </div>
            <dl className="divide-y divide-[#E2E8F0] text-sm">
              <div className="px-5 py-3 grid grid-cols-1 sm:grid-cols-3 gap-1">
                <dt className="text-[#64748B]">Full name</dt>
                <dd className="sm:col-span-2 text-[#0F172A] font-medium">
                  {computeFullName(currentUser)}
                </dd>
              </div>
              <div className="px-5 py-3 grid grid-cols-1 sm:grid-cols-3 gap-1">
                <dt className="text-[#64748B]">Username</dt>
                <dd className="sm:col-span-2 font-mono text-[#0F172A]">
                  {currentUser.credentials.username}
                </dd>
              </div>
              <div className="px-5 py-3 grid grid-cols-1 sm:grid-cols-3 gap-1">
                <dt className="text-[#64748B]">Primary email</dt>
                <dd className="sm:col-span-2 text-[#0F172A] break-all">
                  {currentUser.credentials.email}
                </dd>
              </div>
              <div className="px-5 py-3 grid grid-cols-1 sm:grid-cols-3 gap-1">
                <dt className="text-[#64748B]">SACE number</dt>
                <dd className="sm:col-span-2 font-mono text-[#0F172A] tabular-nums">
                  {currentUser.profile.saceNumber || 'Not registered'}
                </dd>
              </div>
              <div className="px-5 py-3 grid grid-cols-1 sm:grid-cols-3 gap-1">
                <dt className="text-[#64748B]">PERSAL number</dt>
                <dd className="sm:col-span-2 font-mono text-[#0F172A] tabular-nums">
                  {currentUser.profile.persalNumber || 'Not assigned'}
                </dd>
              </div>
              <div className="px-5 py-3 grid grid-cols-1 sm:grid-cols-3 gap-1">
                <dt className="text-[#64748B]">Date of birth</dt>
                <dd className="sm:col-span-2 text-[#0F172A] tabular-nums">
                  {formatEpochDate(currentUser.profile.dateOfBirth)}
                </dd>
              </div>
              <div className="px-5 py-3 grid grid-cols-1 sm:grid-cols-3 gap-1">
                <dt className="text-[#64748B]">User ID</dt>
                <dd className="sm:col-span-2 font-mono text-xs text-[#475569] break-all tabular-nums">
                  {currentUser.id}
                </dd>
              </div>
            </dl>
          </div>

          {/* District distribution */}
          <div className="bg-white border border-[#E2E8F0] rounded-lg overflow-hidden">
            <div className="px-5 py-4 border-b border-[#E2E8F0] flex items-center justify-between gap-4">
              <h2 className="text-base font-semibold text-[#0F172A]">Personnel by jurisdiction</h2>
              <button
                type="button"
                onClick={() => setActiveSection('directory')}
                className="inline-flex items-center gap-1 text-xs font-medium text-[#0F4C5C] hover:underline whitespace-nowrap shrink-0"
              >
                <span>Open directory</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </button>
            </div>
            <div className="divide-y divide-[#E2E8F0]">
              {districtSummary.map(([name, count]) => {
                const pct = users.length > 0 ? Math.round((count / users.length) * 100) : 0;
                return (
                  <div key={name} className="px-5 py-3 flex items-center gap-4">
                    <span className="text-sm text-[#0F172A] flex-1 truncate">{name}</span>
                    <div className="hidden sm:block w-36 h-1.5 bg-[#E2E8F0] rounded-full overflow-hidden">
                      <div
                        className="h-full bg-[#0F4C5C] rounded-full"
                        style={{ width: `${Math.max(pct, 8)}%` }}
                      />
                    </div>
                    <span className="text-xs font-mono text-[#475569] w-12 text-right tabular-nums">
                      {count} ({pct}%)
                    </span>
                  </div>
                );
              })}
            </div>
          </div>
        </section>

        {/* Recent domain events */}
        <section className="lg:col-span-5">
          <div className="bg-white border border-[#E2E8F0] rounded-lg overflow-hidden">
            <div className="px-5 py-4 border-b border-[#E2E8F0] flex items-center justify-between gap-4">
              <h2 className="text-base font-semibold text-[#0F172A]">Recent activity</h2>
              <button
                type="button"
                onClick={() => setActiveSection('activity')}
                className="inline-flex items-center gap-1 text-xs font-medium text-[#0F4C5C] hover:underline whitespace-nowrap shrink-0"
              >
                <span>View all</span>
                <ArrowRight className="w-3.5 h-3.5" />
              </button>
            </div>
            {recentEvents.length === 0 ? (
              <div className="px-5 py-10 text-center text-sm text-[#64748B]">
                No domain events recorded yet.
              </div>
            ) : (
              <ul className="divide-y divide-[#E2E8F0]">
                {recentEvents.map((ev) => (
                  <li key={ev.id} className="px-5 py-3.5">
                    <p className="text-sm text-[#0F172A] leading-snug">{ev.summary}</p>
                    <p className="text-xs text-[#64748B] mt-1 tabular-nums">
                      {ev.detail && (
                        <>
                          <span className="text-[#475569]">{ev.detail}</span>
                          <span className="mx-1.5" aria-hidden="true">·</span>
                        </>
                      )}
                      <span>{formatEpochDateTime(ev.timestamp)}</span>
                    </p>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </section>
      </div>
    </div>
  );
}
