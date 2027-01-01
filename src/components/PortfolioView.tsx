import React, { useState } from 'react';
import { Award, CheckCircle2, Lock } from 'lucide-react';
import { BADGE_CATALOG, CERTIFICATE_CATALOG } from '../domain/catalog';
import { computeFullName, formatDesignation, formatJurisdiction } from '../domain/types';
import { useElevate } from '../context/ElevateContext';
import { StatusLabel } from './StatusLabel';

export function PortfolioView() {
  const {
    users,
    currentUser,
    selectedUserId,
    openUserPortfolio,
    openUserProfile,
    getPortfolioForUser,
    grantCertificate,
    removeCertificate,
    grantBadge,
    removeBadge,
  } = useElevate();

  const [error, setError] = useState<string | null>(null);

  const targetUser =
    users.find((u) => u.id === selectedUserId) ?? currentUser ?? users[0] ?? null;

  if (!targetUser) return null;

  const portfolio = getPortfolioForUser(targetUser.id);

  function handleAwardCert(code: string) {
    setError(null);
    try {
      grantCertificate(targetUser.id, code);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to award certificate.');
    }
  }

  function handleRevokeCert(code: string) {
    setError(null);
    removeCertificate(targetUser.id, code);
  }

  function handleAwardBadge(name: string) {
    setError(null);
    try {
      grantBadge(targetUser.id, name);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to award badge.');
    }
  }

  return (
    <div className="space-y-8 max-w-5xl">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-5 border-b border-[#E2E8F0]">
        <div>
          <div className="flex items-center gap-3 flex-wrap">
            <h1 className="text-2xl font-semibold tracking-tight text-[#0F172A]">
              Portfolio · {computeFullName(targetUser)}
            </h1>
            <StatusLabel status={targetUser.status} />
          </div>
          <p className="text-xs text-[#64748B] mt-1 tabular-nums">
            {formatDesignation(targetUser.profile.designation)}
            <span className="mx-1.5" aria-hidden="true">·</span>
            {formatJurisdiction(targetUser.profile.jurisdiction)}
            <span className="mx-1.5" aria-hidden="true">·</span>
            {portfolio.certificates.length} of {CERTIFICATE_CATALOG.length} certificates
            <span className="mx-1.5" aria-hidden="true">·</span>
            {portfolio.badges.length} of {BADGE_CATALOG.length} badges
          </p>
        </div>
        <div className="flex items-center gap-2.5 flex-wrap">
          <select
            aria-label="Select personnel portfolio"
            value={targetUser.id}
            onChange={(e) => {
              setError(null);
              openUserPortfolio(e.target.value);
            }}
            className="px-3 py-2 text-xs bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
          >
            {users.map((u) => (
              <option key={u.id} value={u.id}>
                {computeFullName(u)} ({u.credentials.username})
              </option>
            ))}
          </select>
          <button
            type="button"
            onClick={() => openUserProfile(targetUser.id)}
            className="px-3.5 py-2 text-xs font-medium text-[#0F172A] bg-white border border-[#E2E8F0] hover:bg-[#F8FAFC] rounded-md whitespace-nowrap shrink-0"
          >
            View profile
          </button>
        </div>
      </div>

      {error && (
        <div
          role="alert"
          className="px-4 py-3 text-sm text-[#B91C1C] bg-[#FEF2F2] border border-[#FECACA] rounded-md"
        >
          {error}
        </div>
      )}

      {/* Certificates section */}
      <section className="space-y-4">
        <div className="flex items-baseline justify-between gap-4">
          <h2 className="text-lg font-semibold text-[#0F172A]">Certificates</h2>
          <p className="text-xs text-[#64748B]">Prerequisite pathways enforced before awarding</p>
        </div>

        <div className="bg-white border border-[#E2E8F0] rounded-lg divide-y divide-[#E2E8F0]">
          {CERTIFICATE_CATALOG.map((cert) => {
            const earned = portfolio.certificates.includes(cert.code);
            const missingPrereqs = cert.prerequisites.filter(
              (pre) => !portfolio.certificates.includes(pre),
            );
            const prereqsMet = missingPrereqs.length === 0;

            return (
              <div
                key={cert.code}
                className="p-5 flex flex-col sm:flex-row sm:items-start justify-between gap-4"
              >
                <div className="space-y-1.5 max-w-2xl">
                  <div className="flex items-center gap-2.5 flex-wrap">
                    <span className="font-mono text-xs text-[#64748B] tabular-nums">{cert.code}</span>
                    <span className="text-sm font-semibold text-[#0F172A]">{cert.name}</span>
                    {earned && (
                      <span className="inline-flex items-center gap-1 text-xs font-medium text-[#15803D]">
                        <CheckCircle2 className="w-3.5 h-3.5" />
                        <span>Earned</span>
                      </span>
                    )}
                    {!earned && !prereqsMet && (
                      <span className="inline-flex items-center gap-1 text-xs font-medium text-[#B45309]">
                        <Lock className="w-3.5 h-3.5" />
                        <span>Requires {missingPrereqs.join(', ')}</span>
                      </span>
                    )}
                  </div>
                  <p className="text-sm text-[#475569] leading-relaxed">{cert.description}</p>
                  {cert.prerequisites.length > 0 && (
                    <p className="text-xs text-[#64748B] tabular-nums">
                      Prerequisites: <span className="font-mono">{cert.prerequisites.join(', ')}</span>
                    </p>
                  )}
                </div>

                <div className="shrink-0">
                  {earned ? (
                    <button
                      type="button"
                      onClick={() => handleRevokeCert(cert.code)}
                      className="px-3.5 py-2 text-xs font-medium text-[#475569] bg-white border border-[#E2E8F0] hover:text-[#B91C1C] hover:border-[#FECACA] rounded-md whitespace-nowrap"
                    >
                      Revoke
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => handleAwardCert(cert.code)}
                      className={`px-3.5 py-2 text-xs font-medium rounded-md whitespace-nowrap ${
                        prereqsMet
                          ? 'text-white bg-[#0F4C5C] hover:bg-[#0B3A47]'
                          : 'text-[#64748B] bg-[#F1F5F9] border border-[#E2E8F0] hover:bg-[#E2E8F0]'
                      }`}
                    >
                      Award certificate
                    </button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      </section>

      {/* Badges section */}
      <section className="space-y-4">
        <div className="flex items-baseline justify-between gap-4">
          <h2 className="text-lg font-semibold text-[#0F172A]">Badges</h2>
          <p className="text-xs text-[#64748B]">Categorised professional recognitions</p>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {BADGE_CATALOG.map((badge) => {
            const earned = portfolio.badges.includes(badge.name);
            return (
              <div
                key={badge.name}
                className="bg-white border border-[#E2E8F0] rounded-lg p-5 flex flex-col justify-between gap-4"
              >
                <div>
                  <p className="text-xs text-[#64748B] mb-1">
                    {badge.category}
                    {earned && (
                      <>
                        <span className="mx-1.5" aria-hidden="true">·</span>
                        <span className="text-[#15803D] font-medium">Awarded</span>
                      </>
                    )}
                  </p>
                  <div className="flex items-center gap-2">
                    <Award
                      className={`w-4 h-4 shrink-0 ${earned ? 'text-[#0F4C5C]' : 'text-[#94A3B8]'}`}
                    />
                    <h3 className="text-sm font-semibold text-[#0F172A]">{badge.name}</h3>
                  </div>
                  <p className="text-sm text-[#475569] mt-1.5 leading-relaxed">{badge.description}</p>
                </div>

                <div className="flex justify-end">
                  {earned ? (
                    <button
                      type="button"
                      onClick={() => removeBadge(targetUser.id, badge.name)}
                      className="px-3 py-1.5 text-xs font-medium text-[#475569] bg-white border border-[#E2E8F0] hover:text-[#B91C1C] rounded-md"
                    >
                      Revoke
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => handleAwardBadge(badge.name)}
                      className="px-3 py-1.5 text-xs font-medium text-[#0F4C5C] bg-[#EBF3F5] hover:bg-[#DCE9EC] rounded-md"
                    >
                      Award badge
                    </button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      </section>
    </div>
  );
}
