import React, { useEffect, useState } from 'react';
import { Lock, Plus, Trash2 } from 'lucide-react';
import {
  DESIGNATION_OPTIONS,
  DesignationValue,
  ECDOE_DISTRICTS,
  EducationJurisdiction,
  Ethnicity,
  Gender,
  JurisdictionCategory,
  UserStatus,
  computeFullName,
} from '../domain/types';
import {
  FAMILY_NAME_MAX_LENGTH,
  FIRST_NAME_MAX_LENGTH,
  JURISDICTION_MAX_LENGTH,
  PERSAL_MAX_LENGTH,
  SACE_MAX_LENGTH,
  USERNAME_MAX_LENGTH,
  dateInputToEpoch,
  epochToDateInput,
  formatEpochDateTime,
} from '../domain/validation';
import { useElevate } from '../context/ElevateContext';
import { StatusLabel } from './StatusLabel';

type ProfileTab = 'profile' | 'credentials';

export function ProfileView() {
  const {
    users,
    currentUser,
    selectedUserId,
    openUserProfile,
    openUserPortfolio,
    saveProfile,
    saveCredentials,
    changePassword,
    changeStatus,
  } = useElevate();

  const targetUser =
    users.find((u) => u.id === selectedUserId) ?? currentUser ?? users[0] ?? null;

  const [tab, setTab] = useState<ProfileTab>('profile');
  const [error, setError] = useState<string | null>(null);

  // Profile form state
  const [firstNames, setFirstNames] = useState<string[]>([]);
  const [newFirstName, setNewFirstName] = useState('');
  const [familyName, setFamilyName] = useState('');
  const [dob, setDob] = useState('');
  const [ethnicity, setEthnicity] = useState<Ethnicity>(Ethnicity.African);
  const [gender, setGender] = useState<Gender>(Gender.Other);
  const [isDisabled, setIsDisabled] = useState(false);
  const [designation, setDesignation] = useState<DesignationValue>('unspecified');
  const [saceNumber, setSaceNumber] = useState('');
  const [persalNumber, setPersalNumber] = useState('');
  const [jurisdictionCategory, setJurisdictionCategory] = useState<JurisdictionCategory>(
    JurisdictionCategory.Unspecified,
  );
  const [districtName, setDistrictName] = useState<string>(ECDOE_DISTRICTS[0].name);
  const [cmcName, setCmcName] = useState('');
  const [contactNumbers, setContactNumbers] = useState<string[]>([]);
  const [newContactNumber, setNewContactNumber] = useState('');
  const [contactEmails, setContactEmails] = useState<string[]>([]);
  const [newContactEmail, setNewContactEmail] = useState('');

  // Credentials & security form state
  const [username, setUsername] = useState('');
  const [primaryEmail, setPrimaryEmail] = useState('');
  const [requirePwChange, setRequirePwChange] = useState(false);
  const [newPassword, setNewPassword] = useState('');
  const [credError, setCredError] = useState<string | null>(null);

  useEffect(() => {
    if (!targetUser) return;
    setFirstNames(targetUser.profile.firstNames);
    setNewFirstName('');
    setFamilyName(targetUser.profile.familyName);
    setDob(epochToDateInput(targetUser.profile.dateOfBirth));
    setEthnicity(targetUser.profile.ethnicity);
    setGender(targetUser.profile.gender);
    setIsDisabled(targetUser.profile.isDisabled);
    setDesignation(targetUser.profile.designation);
    setSaceNumber(targetUser.profile.saceNumber ?? '');
    setPersalNumber(targetUser.profile.persalNumber ?? '');
    setJurisdictionCategory(targetUser.profile.jurisdiction.category);
    if (targetUser.profile.jurisdiction.category === JurisdictionCategory.District) {
      setDistrictName(targetUser.profile.jurisdiction.name);
      setCmcName('');
    } else if (targetUser.profile.jurisdiction.category === JurisdictionCategory.Circuit) {
      setCmcName(targetUser.profile.jurisdiction.name);
    } else {
      setCmcName('');
    }
    setContactNumbers(targetUser.profile.contactNumbers);
    setNewContactNumber('');
    setContactEmails(targetUser.profile.contactEmails);
    setNewContactEmail('');

    setUsername(targetUser.credentials.username);
    setPrimaryEmail(targetUser.credentials.email);
    setRequirePwChange(targetUser.meta.updatePassword);
    setNewPassword('');
    setError(null);
    setCredError(null);
  }, [targetUser]);

  if (!targetUser) {
    return (
      <div className="bg-white border border-[#E2E8F0] rounded-lg p-10 text-center text-sm text-[#64748B]">
        Select an account to view its profile.
      </div>
    );
  }

  const isArchived = targetUser.status === UserStatus.Archived;

  function buildJurisdiction(): EducationJurisdiction {
    if (jurisdictionCategory === JurisdictionCategory.HeadOffice) {
      return { category: JurisdictionCategory.HeadOffice, name: 'Head Office' };
    }
    if (jurisdictionCategory === JurisdictionCategory.District) {
      return { category: JurisdictionCategory.District, name: districtName };
    }
    if (jurisdictionCategory === JurisdictionCategory.Circuit) {
      return { category: JurisdictionCategory.Circuit, name: cmcName.trim() || 'Unnamed CMC' };
    }
    return { category: JurisdictionCategory.Unspecified, name: 'unspecified' };
  }

  function handleAddFirstName() {
    const trimmed = newFirstName.trim();
    if (!trimmed) return;
    if (trimmed.length > FIRST_NAME_MAX_LENGTH) {
      setError(`Each first name must be ${FIRST_NAME_MAX_LENGTH} characters or fewer.`);
      return;
    }
    setFirstNames((prev) => [...prev, trimmed]);
    setNewFirstName('');
    setError(null);
  }

  function handleAddContactNumber() {
    const trimmed = newContactNumber.trim();
    if (!trimmed) return;
    if (!contactNumbers.includes(trimmed)) {
      setContactNumbers((prev) => [...prev, trimmed]);
    }
    setNewContactNumber('');
  }

  function handleAddContactEmail() {
    const trimmed = newContactEmail.trim();
    if (!trimmed) return;
    if (!contactEmails.includes(trimmed)) {
      setContactEmails((prev) => [...prev, trimmed]);
    }
    setNewContactEmail('');
  }

  function handleSaveProfile(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      const pendingFirstNames = newFirstName.trim()
        ? [...firstNames, newFirstName.trim()]
        : firstNames;
      const pendingContacts = newContactNumber.trim()
        ? Array.from(new Set([...contactNumbers, newContactNumber.trim()]))
        : contactNumbers;
      const pendingEmails = newContactEmail.trim()
        ? Array.from(new Set([...contactEmails, newContactEmail.trim()]))
        : contactEmails;

      saveProfile({
        id: targetUser.id,
        firstNames: pendingFirstNames,
        familyName,
        dateOfBirth: dateInputToEpoch(dob),
        ethnicity,
        gender,
        isDisabled,
        designation,
        saceNumber: saceNumber.trim() || null,
        persalNumber: persalNumber.trim() || null,
        jurisdiction: buildJurisdiction(),
        contactNumbers: pendingContacts,
        contactEmails: pendingEmails,
      });
      setNewFirstName('');
      setNewContactNumber('');
      setNewContactEmail('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to save profile.');
    }
  }

  function handleSaveCredentials(e: React.FormEvent) {
    e.preventDefault();
    setCredError(null);
    try {
      saveCredentials(
        targetUser.id,
        { username, email: primaryEmail },
        requirePwChange,
      );
    } catch (err) {
      setCredError(err instanceof Error ? err.message : 'Unable to update credentials.');
    }
  }

  async function handlePasswordReset(e: React.FormEvent) {
    e.preventDefault();
    setCredError(null);
    try {
      await changePassword(targetUser.id, newPassword);
      setNewPassword('');
    } catch (err) {
      setCredError(err instanceof Error ? err.message : 'Unable to update password.');
    }
  }

  return (
    <div className="space-y-6 max-w-4xl">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 pb-5 border-b border-[#E2E8F0]">
        <div>
          <div className="flex items-center gap-3 flex-wrap">
            <h1 className="text-2xl font-semibold tracking-tight text-[#0F172A]">
              {computeFullName(targetUser)}
            </h1>
            <StatusLabel status={targetUser.status} />
          </div>
          <p className="text-xs text-[#64748B] mt-1 font-mono tabular-nums">
            {targetUser.credentials.username}
            <span className="mx-1.5 font-sans" aria-hidden="true">·</span>
            {targetUser.credentials.email}
            <span className="mx-1.5 font-sans" aria-hidden="true">·</span>
            Updated {formatEpochDateTime(targetUser.meta.tsUpdated)}
          </p>
        </div>

        <div className="flex items-center gap-2.5 flex-wrap">
          <select
            aria-label="Switch personnel account"
            value={targetUser.id}
            onChange={(e) => openUserProfile(e.target.value)}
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
            onClick={() => openUserPortfolio(targetUser.id)}
            className="px-3.5 py-2 text-xs font-medium text-[#0F172A] bg-white border border-[#E2E8F0] hover:bg-[#F8FAFC] rounded-md whitespace-nowrap shrink-0"
          >
            View portfolio
          </button>
        </div>
      </div>

      {/* Tabs */}
      <div className="inline-flex items-center gap-1 p-1 bg-[#E9ECF1] rounded-md">
        <button
          type="button"
          onClick={() => setTab('profile')}
          className={`px-4 py-1.5 text-sm font-medium rounded whitespace-nowrap transition-colors ${
            tab === 'profile'
              ? 'bg-white text-[#0F172A] shadow-xs'
              : 'text-[#475569] hover:text-[#0F172A]'
          }`}
        >
          Profile details
        </button>
        <button
          type="button"
          onClick={() => setTab('credentials')}
          className={`px-4 py-1.5 text-sm font-medium rounded whitespace-nowrap transition-colors ${
            tab === 'credentials'
              ? 'bg-white text-[#0F172A] shadow-xs'
              : 'text-[#475569] hover:text-[#0F172A]'
          }`}
        >
          Credentials & lifecycle
        </button>
      </div>

      {tab === 'profile' && (
        <form onSubmit={handleSaveProfile} className="space-y-6">
          {isArchived && (
            <div className="flex items-start justify-between gap-4 px-4 py-3.5 bg-[#F8FAFC] border border-[#CBD5E1] rounded-md">
              <div className="flex items-start gap-2.5 text-sm text-[#334155]">
                <Lock className="w-4 h-4 mt-0.5 shrink-0 text-[#475569]" />
                <div>
                  <p className="font-medium text-[#0F172A]">Archived profile is read-only</p>
                  <p className="text-xs text-[#475569] mt-0.5">
                    Per Elevate domain rules, archived accounts cannot have their profile edited.
                    Restore this account to Active to make changes.
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => changeStatus(targetUser.id, UserStatus.Active)}
                className="px-3 py-1.5 text-xs font-medium text-white bg-[#0F4C5C] hover:bg-[#0B3A47] rounded whitespace-nowrap shrink-0"
              >
                Restore to Active
              </button>
            </div>
          )}

          {error && (
            <div
              role="alert"
              className="px-4 py-3 text-sm text-[#B91C1C] bg-[#FEF2F2] border border-[#FECACA] rounded-md"
            >
              {error}
            </div>
          )}

          {/* Personal & demographic details */}
          <section className="bg-white border border-[#E2E8F0] rounded-lg p-6 space-y-5">
            <h2 className="text-base font-semibold text-[#0F172A]">Personal & demographic</h2>

            <div className="space-y-2">
              <label className="block text-sm font-medium text-[#0F172A]">
                First names (max {FIRST_NAME_MAX_LENGTH} chars each)
              </label>
              <div className="divide-y divide-[#E2E8F0] border border-[#E2E8F0] rounded-md">
                {firstNames.length === 0 ? (
                  <p className="px-3 py-2 text-xs text-[#64748B]">No given names added.</p>
                ) : (
                  firstNames.map((fn, idx) => (
                    <div key={`${fn}-${idx}`} className="px-3 py-2 flex items-center justify-between text-sm">
                      <span className="text-[#0F172A]">{fn}</span>
                      <button
                        type="button"
                        disabled={isArchived}
                        onClick={() => setFirstNames((prev) => prev.filter((_, i) => i !== idx))}
                        className="text-[#64748B] hover:text-[#B91C1C] disabled:opacity-40"
                        aria-label={`Remove ${fn}`}
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  ))
                )}
              </div>
              <div className="flex gap-2">
                <input
                  type="text"
                  disabled={isArchived}
                  maxLength={FIRST_NAME_MAX_LENGTH}
                  value={newFirstName}
                  onChange={(e) => setNewFirstName(e.target.value)}
                  placeholder="Add a first name"
                  className="flex-1 px-3 py-2 text-sm border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none"
                />
                <button
                  type="button"
                  disabled={isArchived}
                  onClick={handleAddFirstName}
                  className="inline-flex items-center gap-1 px-3.5 py-2 text-sm font-medium border border-[#E2E8F0] bg-white hover:bg-[#F8FAFC] rounded-md disabled:opacity-40 whitespace-nowrap shrink-0"
                >
                  <Plus className="w-4 h-4" />
                  <span>Add</span>
                </button>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label htmlFor="profile-family-name" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                  Family name (max {FAMILY_NAME_MAX_LENGTH} chars)
                </label>
                <input
                  id="profile-family-name"
                  type="text"
                  disabled={isArchived}
                  maxLength={FAMILY_NAME_MAX_LENGTH}
                  value={familyName}
                  onChange={(e) => setFamilyName(e.target.value)}
                  className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="profile-dob" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                  Date of birth
                </label>
                <input
                  id="profile-dob"
                  type="date"
                  disabled={isArchived}
                  value={dob}
                  onChange={(e) => setDob(e.target.value)}
                  className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none tabular-nums"
                />
              </div>

              <div>
                <label htmlFor="profile-ethnicity" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                  Ethnicity
                </label>
                <select
                  id="profile-ethnicity"
                  disabled={isArchived}
                  value={ethnicity}
                  onChange={(e) => setEthnicity(e.target.value as Ethnicity)}
                  className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none"
                >
                  {Object.values(Ethnicity).map((val) => (
                    <option key={val} value={val}>
                      {val}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="profile-gender" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                  Gender
                </label>
                <select
                  id="profile-gender"
                  disabled={isArchived}
                  value={gender}
                  onChange={(e) => setGender(e.target.value as Gender)}
                  className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none"
                >
                  {Object.values(Gender).map((val) => (
                    <option key={val} value={val}>
                      {val}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <label className="inline-flex items-center gap-2.5 text-sm text-[#0F172A]">
              <input
                type="checkbox"
                disabled={isArchived}
                checked={isDisabled}
                onChange={(e) => setIsDisabled(e.target.checked)}
                className="rounded border-[#CBD5E1] text-[#0F4C5C] focus:ring-[#0F4C5C]"
              />
              <span>Registered disability status</span>
            </label>
          </section>

          {/* Professional & jurisdiction */}
          <section className="bg-white border border-[#E2E8F0] rounded-lg p-6 space-y-5">
            <h2 className="text-base font-semibold text-[#0F172A]">ECDOE role & jurisdiction</h2>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div>
                <label htmlFor="profile-designation" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                  Designation
                </label>
                <select
                  id="profile-designation"
                  disabled={isArchived}
                  value={designation}
                  onChange={(e) => setDesignation(e.target.value as DesignationValue)}
                  className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none"
                >
                  {DESIGNATION_OPTIONS.map((opt) => (
                    <option key={opt.value} value={opt.value}>
                      {opt.label}
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label htmlFor="profile-sace" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                  SACE number
                </label>
                <input
                  id="profile-sace"
                  type="text"
                  disabled={isArchived}
                  maxLength={SACE_MAX_LENGTH}
                  value={saceNumber}
                  onChange={(e) => setSaceNumber(e.target.value)}
                  placeholder="Optional"
                  className="w-full px-3 py-2 text-sm font-mono border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none tabular-nums"
                />
              </div>

              <div>
                <label htmlFor="profile-persal" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                  PERSAL number
                </label>
                <input
                  id="profile-persal"
                  type="text"
                  disabled={isArchived}
                  maxLength={PERSAL_MAX_LENGTH}
                  value={persalNumber}
                  onChange={(e) => setPersalNumber(e.target.value)}
                  placeholder="Optional"
                  className="w-full px-3 py-2 text-sm font-mono border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none tabular-nums"
                />
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label htmlFor="profile-jur-cat" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                  Jurisdiction level
                </label>
                <select
                  id="profile-jur-cat"
                  disabled={isArchived}
                  value={jurisdictionCategory}
                  onChange={(e) => setJurisdictionCategory(e.target.value as JurisdictionCategory)}
                  className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none"
                >
                  <option value={JurisdictionCategory.HeadOffice}>Head Office</option>
                  <option value={JurisdictionCategory.District}>Education District</option>
                  <option value={JurisdictionCategory.Circuit}>Circuit Management Center (CMC)</option>
                  <option value={JurisdictionCategory.Unspecified}>Unspecified</option>
                </select>
              </div>

              {jurisdictionCategory === JurisdictionCategory.District && (
                <div>
                  <label htmlFor="profile-district" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                    District
                  </label>
                  <select
                    id="profile-district"
                    disabled={isArchived}
                    value={districtName}
                    onChange={(e) => setDistrictName(e.target.value)}
                    className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none"
                  >
                    {ECDOE_DISTRICTS.map((d) => (
                      <option key={d.code} value={d.name}>
                        {d.name} ({d.code})
                      </option>
                    ))}
                  </select>
                </div>
              )}

              {jurisdictionCategory === JurisdictionCategory.Circuit && (
                <div>
                  <label htmlFor="profile-cmc" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                    CMC name (max {JURISDICTION_MAX_LENGTH} chars)
                  </label>
                  <input
                    id="profile-cmc"
                    type="text"
                    disabled={isArchived}
                    maxLength={JURISDICTION_MAX_LENGTH}
                    value={cmcName}
                    onChange={(e) => setCmcName(e.target.value)}
                    placeholder="e.g. King Sabata Dalindyebo CMC"
                    className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none"
                  />
                </div>
              )}
            </div>
          </section>

          {/* Contact records */}
          <section className="bg-white border border-[#E2E8F0] rounded-lg p-6 space-y-5">
            <h2 className="text-base font-semibold text-[#0F172A]">Contact records</h2>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <div className="space-y-2">
                <label className="block text-sm font-medium text-[#0F172A]">
                  Telephone numbers (10–15 digits, optional +)
                </label>
                <div className="divide-y divide-[#E2E8F0] border border-[#E2E8F0] rounded-md">
                  {contactNumbers.length === 0 ? (
                    <p className="px-3 py-2 text-xs text-[#64748B]">No contact numbers.</p>
                  ) : (
                    contactNumbers.map((num) => (
                      <div key={num} className="px-3 py-2 flex items-center justify-between text-sm font-mono tabular-nums">
                        <span>{num}</span>
                        <button
                          type="button"
                          disabled={isArchived}
                          onClick={() => setContactNumbers((prev) => prev.filter((c) => c !== num))}
                          className="text-[#64748B] hover:text-[#B91C1C] disabled:opacity-40"
                          aria-label={`Remove ${num}`}
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))
                  )}
                </div>
                <div className="flex gap-2">
                  <input
                    type="tel"
                    disabled={isArchived}
                    value={newContactNumber}
                    onChange={(e) => setNewContactNumber(e.target.value)}
                    placeholder="+27821234567"
                    className="flex-1 px-3 py-2 text-sm font-mono border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none"
                  />
                  <button
                    type="button"
                    disabled={isArchived}
                    onClick={handleAddContactNumber}
                    className="px-3.5 py-2 text-sm font-medium border border-[#E2E8F0] bg-white hover:bg-[#F8FAFC] rounded-md disabled:opacity-40 whitespace-nowrap"
                  >
                    Add
                  </button>
                </div>
              </div>

              <div className="space-y-2">
                <label className="block text-sm font-medium text-[#0F172A]">
                  Secondary contact emails
                </label>
                <div className="divide-y divide-[#E2E8F0] border border-[#E2E8F0] rounded-md">
                  {contactEmails.length === 0 ? (
                    <p className="px-3 py-2 text-xs text-[#64748B]">No secondary emails.</p>
                  ) : (
                    contactEmails.map((em) => (
                      <div key={em} className="px-3 py-2 flex items-center justify-between text-sm">
                        <span className="truncate pr-2">{em}</span>
                        <button
                          type="button"
                          disabled={isArchived}
                          onClick={() => setContactEmails((prev) => prev.filter((c) => c !== em))}
                          className="text-[#64748B] hover:text-[#B91C1C] disabled:opacity-40 shrink-0"
                          aria-label={`Remove ${em}`}
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))
                  )}
                </div>
                <div className="flex gap-2">
                  <input
                    type="email"
                    disabled={isArchived}
                    value={newContactEmail}
                    onChange={(e) => setNewContactEmail(e.target.value)}
                    placeholder="secondary@example.org"
                    className="flex-1 px-3 py-2 text-sm border border-[#E2E8F0] rounded-md disabled:bg-[#F8FAFC] focus:border-[#0F4C5C] focus:outline-none"
                  />
                  <button
                    type="button"
                    disabled={isArchived}
                    onClick={handleAddContactEmail}
                    className="px-3.5 py-2 text-sm font-medium border border-[#E2E8F0] bg-white hover:bg-[#F8FAFC] rounded-md disabled:opacity-40 whitespace-nowrap"
                  >
                    Add
                  </button>
                </div>
              </div>
            </div>
          </section>

          <div className="flex justify-end">
            <button
              type="submit"
              disabled={isArchived}
              className="px-5 py-2.5 text-sm font-medium text-white bg-[#0F4C5C] hover:bg-[#0B3A47] disabled:opacity-40 rounded-md transition-colors"
            >
              Save profile
            </button>
          </div>
        </form>
      )}

      {tab === 'credentials' && (
        <div className="space-y-6">
          {credError && (
            <div
              role="alert"
              className="px-4 py-3 text-sm text-[#B91C1C] bg-[#FEF2F2] border border-[#FECACA] rounded-md"
            >
              {credError}
            </div>
          )}

          {/* Primary credentials */}
          <form onSubmit={handleSaveCredentials} className="bg-white border border-[#E2E8F0] rounded-lg p-6 space-y-4">
            <h2 className="text-base font-semibold text-[#0F172A]">Account credentials</h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label htmlFor="cred-username" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                  Username (max {USERNAME_MAX_LENGTH} chars)
                </label>
                <input
                  id="cred-username"
                  type="text"
                  required
                  maxLength={USERNAME_MAX_LENGTH}
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  className="w-full px-3 py-2 text-sm font-mono border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>
              <div>
                <label htmlFor="cred-email" className="block text-sm font-medium text-[#0F172A] mb-1.5">
                  Primary email
                </label>
                <input
                  id="cred-email"
                  type="email"
                  required
                  value={primaryEmail}
                  onChange={(e) => setPrimaryEmail(e.target.value)}
                  className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>
            </div>

            <label className="inline-flex items-center gap-2.5 text-sm text-[#0F172A]">
              <input
                type="checkbox"
                checked={requirePwChange}
                onChange={(e) => setRequirePwChange(e.target.checked)}
                className="rounded border-[#CBD5E1] text-[#0F4C5C] focus:ring-[#0F4C5C]"
              />
              <span>Require password update on next sign-in</span>
            </label>

            <div className="flex justify-end">
              <button
                type="submit"
                className="px-4 py-2 text-sm font-medium text-white bg-[#0F4C5C] hover:bg-[#0B3A47] rounded-md"
              >
                Update credentials
              </button>
            </div>
          </form>

          {/* Password update */}
          <form onSubmit={handlePasswordReset} className="bg-white border border-[#E2E8F0] rounded-lg p-6 space-y-4">
            <h2 className="text-base font-semibold text-[#0F172A]">Change password</h2>
            <div className="flex flex-col sm:flex-row gap-3">
              <input
                type="password"
                minLength={6}
                required
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                placeholder="New password (minimum 6 characters)"
                className="flex-1 px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
              />
              <button
                type="submit"
                className="px-4 py-2 text-sm font-medium text-[#0F172A] bg-white border border-[#E2E8F0] hover:bg-[#F8FAFC] rounded-md whitespace-nowrap shrink-0"
              >
                Save password
              </button>
            </div>
          </form>

          {/* Account lifecycle status */}
          <section className="bg-white border border-[#E2E8F0] rounded-lg p-6 space-y-4">
            <div className="flex items-center justify-between gap-4">
              <div>
                <h2 className="text-base font-semibold text-[#0F172A]">Account lifecycle status</h2>
                <p className="text-xs text-[#64748B] mt-0.5">
                  Controls sign-in access and whether profile edits are permitted.
                </p>
              </div>
              <StatusLabel status={targetUser.status} />
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-5 gap-2">
              {Object.values(UserStatus).map((st) => {
                const isCurrent = targetUser.status === st;
                return (
                  <button
                    key={st}
                    type="button"
                    disabled={isCurrent}
                    onClick={() => changeStatus(targetUser.id, st)}
                    className={`px-3 py-2 text-xs font-medium border rounded-md transition-colors whitespace-nowrap ${
                      isCurrent
                        ? 'border-[#0F4C5C] bg-[#EBF3F5] text-[#0F4C5C] cursor-default'
                        : 'border-[#E2E8F0] bg-white text-[#475569] hover:text-[#0F172A] hover:bg-[#F8FAFC]'
                    }`}
                  >
                    {st}
                  </button>
                );
              })}
            </div>

            <div className="pt-3 border-t border-[#E2E8F0] text-xs text-[#64748B] flex flex-wrap gap-x-6 gap-y-1 tabular-nums">
              <span>Created {formatEpochDateTime(targetUser.meta.tsCreated)}</span>
              <span>Updated {formatEpochDateTime(targetUser.meta.tsUpdated)}</span>
              <span className="font-mono break-all">ID: {targetUser.id}</span>
            </div>
          </section>
        </div>
      )}
    </div>
  );
}
