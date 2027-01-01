import React, { useState } from 'react';
import { useElevate } from '../context/ElevateContext';

export function ForcePasswordModal() {
  const { currentUser, changePassword, signOut } = useElevate();
  const [nextPassword, setNextPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  if (!currentUser || !currentUser.meta.updatePassword) {
    return null;
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!currentUser) return;
    setError(null);
    if (nextPassword.length < 6) {
      setError('Password must be at least 6 characters long.');
      return;
    }
    if (nextPassword !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }
    setSaving(true);
    try {
      await changePassword(currentUser.id, nextPassword);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to update password.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-[#0F172A]/50 px-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="force-password-title"
    >
      <div className="w-full max-w-md bg-white border border-[#E2E8F0] rounded-lg p-6">
        <h2
          id="force-password-title"
          className="text-lg font-semibold text-[#0F172A]"
        >
          Update your password
        </h2>
        <p className="text-sm text-[#475569] mt-1.5">
          Your account (<span className="font-mono text-[#0F172A]">{currentUser.credentials.username}</span>)
          requires a new password before continuing.
        </p>

        {error && (
          <div
            role="alert"
            className="mt-4 px-3.5 py-2.5 text-sm text-[#B91C1C] bg-[#FEF2F2] border border-[#FECACA] rounded-md"
          >
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          <div>
            <label htmlFor="force-pw-1" className="block text-sm font-medium text-[#0F172A] mb-1.5">
              New password
            </label>
            <input
              id="force-pw-1"
              type="password"
              required
              minLength={6}
              value={nextPassword}
              onChange={(e) => setNextPassword(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
            />
          </div>
          <div>
            <label htmlFor="force-pw-2" className="block text-sm font-medium text-[#0F172A] mb-1.5">
              Confirm new password
            </label>
            <input
              id="force-pw-2"
              type="password"
              required
              minLength={6}
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-[#E2E8F0] rounded-md focus:border-[#0F4C5C] focus:outline-none"
            />
          </div>

          <div className="flex items-center justify-end gap-3 pt-2">
            <button
              type="button"
              onClick={signOut}
              className="px-4 py-2 text-sm font-medium text-[#475569] hover:text-[#0F172A] whitespace-nowrap shrink-0"
            >
              Sign out
            </button>
            <button
              type="submit"
              disabled={saving}
              className="px-4 py-2 text-sm font-medium text-white bg-[#0F4C5C] hover:bg-[#0B3A47] disabled:opacity-60 rounded-md whitespace-nowrap shrink-0"
            >
              {saving ? 'Updating...' : 'Save password'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
