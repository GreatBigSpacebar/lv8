import React, { useMemo, useState } from 'react';
import { DomainEventType, computeFullName } from '../domain/types';
import { formatEpochDateTime } from '../domain/validation';
import { useElevate } from '../context/ElevateContext';

const EVENT_LABELS: Record<DomainEventType, string> = {
  UserContactAdded: 'Contact added',
  UserProfileUpdated: 'Profile updated',
  UserCredentialsUpdated: 'Credentials updated',
  UserStatusChanged: 'Status changed',
  UserPasswordUpdated: 'Password updated',
  UserRegistered: 'Account registered',
  UsersArchived: 'Accounts archived',
  ArchivedUsersDeleted: 'Archived purged',
  CertificateAwarded: 'Certificate awarded',
  CertificateRevoked: 'Certificate revoked',
  BadgeAwarded: 'Badge awarded',
  BadgeRevoked: 'Badge revoked',
};

export function ActivityView() {
  const { events, users } = useElevate();
  const [typeFilter, setTypeFilter] = useState<'ALL' | DomainEventType>('ALL');

  const userLookup = useMemo(() => {
    const map = new Map<string, string>();
    users.forEach((u) => map.set(u.id, computeFullName(u)));
    return map;
  }, [users]);

  const filtered = useMemo(() => {
    if (typeFilter === 'ALL') return events;
    return events.filter((e) => e.type === typeFilter);
  }, [events, typeFilter]);

  return (
    <div className="space-y-6 max-w-4xl">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-5 border-b border-[#E2E8F0]">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-[#0F172A]">Domain activity</h1>
          <p className="text-sm text-[#475569] mt-1 tabular-nums">
            {filtered.length} recorded event{filtered.length === 1 ? '' : 's'}
          </p>
        </div>

        <select
          aria-label="Filter by event type"
          value={typeFilter}
          onChange={(e) => setTypeFilter(e.target.value as 'ALL' | DomainEventType)}
          className="px-3 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
        >
          <option value="ALL">All events</option>
          {(Object.keys(EVENT_LABELS) as DomainEventType[]).map((key) => (
            <option key={key} value={key}>
              {EVENT_LABELS[key]}
            </option>
          ))}
        </select>
      </div>

      <div className="bg-white border border-[#E2E8F0] rounded-lg overflow-hidden">
        {filtered.length === 0 ? (
          <div className="px-5 py-12 text-center text-sm text-[#64748B]">
            No events match this filter.
          </div>
        ) : (
          <ul className="divide-y divide-[#E2E8F0]">
            {filtered.map((ev) => (
              <li
                key={ev.id}
                className="px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-2"
              >
                <div className="min-w-0">
                  <p className="text-sm font-medium text-[#0F172A]">{ev.summary}</p>
                  <p className="text-xs text-[#64748B] mt-0.5">
                    <span>{EVENT_LABELS[ev.type]}</span>
                    {ev.detail && (
                      <>
                        <span className="mx-1.5" aria-hidden="true">·</span>
                        <span>{ev.detail}</span>
                      </>
                    )}
                    {userLookup.has(ev.userId) && (
                      <>
                        <span className="mx-1.5" aria-hidden="true">·</span>
                        <span>{userLookup.get(ev.userId)}</span>
                      </>
                    )}
                  </p>
                </div>
                <time className="text-xs font-mono text-[#64748B] tabular-nums whitespace-nowrap shrink-0">
                  {formatEpochDateTime(ev.timestamp)}
                </time>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
}
