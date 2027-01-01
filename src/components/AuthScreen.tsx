import React, { useState } from 'react';
import { ArrowLeft, Eye, EyeOff } from 'lucide-react';
import {
  DESIGNATION_OPTIONS,
  DesignationValue,
  ECDOE_DISTRICTS,
  EducationJurisdiction,
  JurisdictionCategory,
  UserStatus,
  computeFullName,
  formatDesignation,
} from '../domain/types';
import {
  FAMILY_NAME_MAX_LENGTH,
  FIRST_NAME_MAX_LENGTH,
  USERNAME_MAX_LENGTH,
} from '../domain/validation';
import { useElevate } from '../context/ElevateContext';
import { DEMO_ACCESS_NOTE } from '../services/seed';
import { StatusLabel } from './StatusLabel';
import campusImageSrc from '../assets/images/elevate_auth_campus_1798794114625.jpg';

type AuthMode = 'signin' | 'signup' | 'forgot';

const CAMPUS_IMAGE_SRC = campusImageSrc;

export function AuthScreen() {
  const { users, signIn, signUp, resetPassword } = useElevate();
  const [mode, setMode] = useState<AuthMode>('signin');
  const [imgFailed, setImgFailed] = useState(false);

  // Sign-in form
  const [identifier, setIdentifier] = useState('sdlamini');
  const [password, setPassword] = useState(DEMO_ACCESS_NOTE);
  const [showPassword, setShowPassword] = useState(false);

  // Sign-up form
  const [signupUsername, setSignupUsername] = useState('');
  const [signupEmail, setSignupEmail] = useState('');
  const [signupPassword, setSignupPassword] = useState('');
  const [signupFirstName, setSignupFirstName] = useState('');
  const [signupFamilyName, setSignupFamilyName] = useState('');
  const [signupDesignation, setSignupDesignation] = useState<DesignationValue>('educator:doe');
  const [signupJurisdiction, setSignupJurisdiction] = useState<string>('Buffalo City Metropolitan');

  // Forgot password form
  const [forgotIdentifier, setForgotIdentifier] = useState('');
  const [forgotNewPassword, setForgotNewPassword] = useState('');

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const demoAccounts = users.filter((u) =>
    ['sdlamini', 'tndlovu', 'padams', 'pnaidoo'].includes(u.credentials.username),
  );

  function switchMode(next: AuthMode) {
    setMode(next);
    setError(null);
    setNotice(null);
  }

  async function handleSignIn(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setNotice(null);
    setSubmitting(true);
    try {
      await signIn(identifier, password);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to sign in.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleSignUp(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setNotice(null);
    setSubmitting(true);
    try {
      const jurisdiction: EducationJurisdiction =
        signupJurisdiction === 'Head Office'
          ? { category: JurisdictionCategory.HeadOffice, name: 'Head Office' }
          : signupJurisdiction === 'unspecified'
            ? { category: JurisdictionCategory.Unspecified, name: 'unspecified' }
            : { category: JurisdictionCategory.District, name: signupJurisdiction };

      await signUp({
        username: signupUsername,
        email: signupEmail,
        password: signupPassword,
        firstName: signupFirstName,
        familyName: signupFamilyName,
        designation: signupDesignation,
        jurisdiction,
      });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to create account.');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleForgot(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setNotice(null);
    setSubmitting(true);
    try {
      await resetPassword(forgotIdentifier, forgotNewPassword);
      setIdentifier(forgotIdentifier.trim());
      setPassword(forgotNewPassword);
      setNotice('Password reset complete. You can sign in with your new password.');
      setMode('signin');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to reset password.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="min-h-screen bg-[#F6F7F9] grid grid-cols-1 lg:grid-cols-12 items-stretch">
      {/* Architectural editorial panel */}
      <aside className="relative hidden lg:flex lg:col-span-5 flex-col justify-end overflow-hidden bg-[#0F2A33] min-h-screen">
        {!imgFailed ? (
          <img
            src={CAMPUS_IMAGE_SRC}
            alt="Contemporary South African civic education building courtyard"
            referrerPolicy="no-referrer"
            onError={() => setImgFailed(true)}
            className="absolute inset-0 w-full h-full object-cover object-center"
          />
        ) : (
          <div className="absolute inset-0 bg-gradient-to-br from-[#0F4C5C] via-[#133A46] to-[#0F172A]" />
        )}
        <div
          className="absolute inset-0 bg-gradient-to-t from-[#081920]/90 via-[#081920]/35 to-[#081920]/15"
          aria-hidden="true"
        />
        <div className="relative z-10 p-10 xl:p-12 text-white">
          <p className="text-xs font-medium tracking-wide text-white/80 mb-3">
            Eastern Cape Department of Education
          </p>
          <h1 className="text-3xl xl:text-4xl font-semibold tracking-tight leading-tight text-balance">
            Elevate
          </h1>
          <p className="mt-3 text-sm leading-relaxed text-white/85 max-w-md">
            Professional development, educator profile administration, district jurisdiction
            records, and credential portfolios across the Eastern Cape.
          </p>
          <p className="mt-6 text-xs text-white/65">
            Interactive browser showcase for the Kotlin Multiplatform &amp; Ktor MVP
          </p>
        </div>
      </aside>

      {/* Form panel */}
      <main className="lg:col-span-7 flex flex-col justify-center px-6 py-10 sm:px-12 lg:px-16 xl:px-24">
        <div className="w-full max-w-md mx-auto">
          <div className="lg:hidden mb-8">
            <h1 className="text-2xl font-semibold tracking-tight text-[#0F172A]">Elevate</h1>
            <p className="text-xs text-[#475569] mt-1">
              Eastern Cape Department of Education
            </p>
          </div>

          {mode !== 'signin' && (
            <button
              type="button"
              onClick={() => switchMode('signin')}
              className="inline-flex items-center gap-1.5 text-sm font-medium text-[#475569] hover:text-[#0F172A] mb-6 transition-colors whitespace-nowrap shrink-0"
            >
              <ArrowLeft className="w-4 h-4" />
              <span>Back to sign in</span>
            </button>
          )}

          <header className="mb-7">
            <h2 className="text-2xl font-semibold tracking-tight text-[#0F172A]">
              {mode === 'signin' && 'Sign in to Elevate'}
              {mode === 'signup' && 'Create an account'}
              {mode === 'forgot' && 'Reset your password'}
            </h2>
            <p className="text-sm text-[#475569] mt-1.5">
              {mode === 'signin' &&
                'Enter your username or department email address to access your profile and portfolio.'}
              {mode === 'signup' &&
                'Register your educator or official account with a unique username and email.'}
              {mode === 'forgot' &&
                'Verify your username or registered email address to set a new password.'}
            </p>
          </header>

          {notice && (
            <div className="mb-5 px-4 py-3 text-sm text-[#15803D] bg-[#F0FDF4] border border-[#BBF7D0] rounded-md">
              {notice}
            </div>
          )}

          {error && (
            <div
              role="alert"
              className="mb-5 px-4 py-3 text-sm text-[#B91C1C] bg-[#FEF2F2] border border-[#FECACA] rounded-md"
            >
              {error}
            </div>
          )}

          {mode === 'signin' && (
            <form onSubmit={handleSignIn} className="space-y-4">
              <div>
                <label
                  htmlFor="signin-identifier"
                  className="block text-sm font-medium text-[#0F172A] mb-1.5"
                >
                  Username or email
                </label>
                <input
                  id="signin-identifier"
                  type="text"
                  required
                  value={identifier}
                  onChange={(e) => setIdentifier(e.target.value)}
                  autoComplete="username"
                  placeholder="sdlamini or name@ecdoe.org.za"
                  className="w-full px-3.5 py-2.5 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] placeholder:text-[#94A3B8] focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>

              <div>
                <div className="flex items-center justify-between mb-1.5">
                  <label
                    htmlFor="signin-password"
                    className="block text-sm font-medium text-[#0F172A]"
                  >
                    Password
                  </label>
                  <button
                    type="button"
                    onClick={() => switchMode('forgot')}
                    className="text-xs font-medium text-[#0F4C5C] hover:underline whitespace-nowrap shrink-0"
                  >
                    Forgot password?
                  </button>
                </div>
                <div className="relative">
                  <input
                    id="signin-password"
                    type={showPassword ? 'text' : 'password'}
                    required
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    autoComplete="current-password"
                    className="w-full pl-3.5 pr-10 py-2.5 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
                  />
                  <button
                    type="button"
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    onClick={() => setShowPassword((v) => !v)}
                    className="absolute right-2.5 top-1/2 -translate-y-1/2 p-1 text-[#64748B] hover:text-[#0F172A]"
                  >
                    {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                  </button>
                </div>
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="w-full mt-2 py-2.5 px-4 text-sm font-medium text-white bg-[#0F4C5C] hover:bg-[#0B3A47] disabled:opacity-60 rounded-md transition-colors"
              >
                {submitting ? 'Signing in...' : 'Sign in'}
              </button>

              <p className="text-sm text-[#475569] text-center pt-2">
                New to Elevate?{' '}
                <button
                  type="button"
                  onClick={() => switchMode('signup')}
                  className="font-medium text-[#0F4C5C] hover:underline"
                >
                  Create an account
                </button>
              </p>

              {/* Quick demo account selector */}
              <div className="pt-6 mt-6 border-t border-[#E2E8F0]">
                <div className="flex items-center justify-between mb-3">
                  <p className="text-xs font-medium text-[#475569]">
                    Demo accounts (password: <span className="font-mono text-[#0F172A]">{DEMO_ACCESS_NOTE}</span>)
                  </p>
                </div>
                <div className="divide-y divide-[#E2E8F0] border border-[#E2E8F0] rounded-md bg-white overflow-hidden">
                  {demoAccounts.map((acct) => (
                    <button
                      key={acct.id}
                      type="button"
                      onClick={() => {
                        setIdentifier(acct.credentials.username);
                        setPassword(DEMO_ACCESS_NOTE);
                        setError(null);
                      }}
                      className="w-full px-3.5 py-2.5 flex items-center justify-between text-left hover:bg-[#F6F7F9] transition-colors"
                    >
                      <div className="min-w-0 pr-3">
                        <div className="text-sm font-medium text-[#0F172A] truncate">
                          {computeFullName(acct)}
                        </div>
                        <div className="text-xs text-[#64748B] truncate">
                          <span className="font-mono">{acct.credentials.username}</span>
                          <span className="mx-1.5" aria-hidden="true">·</span>
                          <span>{formatDesignation(acct.profile.designation)}</span>
                          {acct.meta.updatePassword && acct.status === UserStatus.Active && (
                            <>
                              <span className="mx-1.5" aria-hidden="true">·</span>
                              <span>Password change required</span>
                            </>
                          )}
                        </div>
                      </div>
                      <StatusLabel status={acct.status} />
                    </button>
                  ))}
                </div>
              </div>
            </form>
          )}

          {mode === 'signup' && (
            <form onSubmit={handleSignUp} className="space-y-4">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                <div>
                  <label
                    htmlFor="signup-first-name"
                    className="block text-sm font-medium text-[#0F172A] mb-1.5"
                  >
                    First name
                  </label>
                  <input
                    id="signup-first-name"
                    type="text"
                    maxLength={FIRST_NAME_MAX_LENGTH}
                    required
                    value={signupFirstName}
                    onChange={(e) => setSignupFirstName(e.target.value)}
                    className="w-full px-3 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
                  />
                </div>
                <div>
                  <label
                    htmlFor="signup-family-name"
                    className="block text-sm font-medium text-[#0F172A] mb-1.5"
                  >
                    Family name
                  </label>
                  <input
                    id="signup-family-name"
                    type="text"
                    maxLength={FAMILY_NAME_MAX_LENGTH}
                    required
                    value={signupFamilyName}
                    onChange={(e) => setSignupFamilyName(e.target.value)}
                    className="w-full px-3 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
                  />
                </div>
              </div>

              <div>
                <label
                  htmlFor="signup-username"
                  className="block text-sm font-medium text-[#0F172A] mb-1.5"
                >
                  Username
                </label>
                <input
                  id="signup-username"
                  type="text"
                  maxLength={USERNAME_MAX_LENGTH}
                  required
                  value={signupUsername}
                  onChange={(e) => setSignupUsername(e.target.value)}
                  placeholder="e.g. zmalinga"
                  className="w-full px-3 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="signup-email"
                  className="block text-sm font-medium text-[#0F172A] mb-1.5"
                >
                  Primary email
                </label>
                <input
                  id="signup-email"
                  type="email"
                  required
                  value={signupEmail}
                  onChange={(e) => setSignupEmail(e.target.value)}
                  placeholder="name@ecdoe.org.za"
                  className="w-full px-3 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                <div>
                  <label
                    htmlFor="signup-designation"
                    className="block text-sm font-medium text-[#0F172A] mb-1.5"
                  >
                    Designation
                  </label>
                  <select
                    id="signup-designation"
                    value={signupDesignation}
                    onChange={(e) => setSignupDesignation(e.target.value as DesignationValue)}
                    className="w-full px-3 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
                  >
                    {DESIGNATION_OPTIONS.map((opt) => (
                      <option key={opt.value} value={opt.value}>
                        {opt.label}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label
                    htmlFor="signup-jurisdiction"
                    className="block text-sm font-medium text-[#0F172A] mb-1.5"
                  >
                    Jurisdiction
                  </label>
                  <select
                    id="signup-jurisdiction"
                    value={signupJurisdiction}
                    onChange={(e) => setSignupJurisdiction(e.target.value)}
                    className="w-full px-3 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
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
                <label
                  htmlFor="signup-password"
                  className="block text-sm font-medium text-[#0F172A] mb-1.5"
                >
                  Password
                </label>
                <input
                  id="signup-password"
                  type="password"
                  minLength={6}
                  required
                  value={signupPassword}
                  onChange={(e) => setSignupPassword(e.target.value)}
                  placeholder="Minimum 6 characters"
                  className="w-full px-3 py-2 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="w-full py-2.5 px-4 text-sm font-medium text-white bg-[#0F4C5C] hover:bg-[#0B3A47] disabled:opacity-60 rounded-md transition-colors"
              >
                {submitting ? 'Creating account...' : 'Create account'}
              </button>
            </form>
          )}

          {mode === 'forgot' && (
            <form onSubmit={handleForgot} className="space-y-4">
              <div>
                <label
                  htmlFor="forgot-identifier"
                  className="block text-sm font-medium text-[#0F172A] mb-1.5"
                >
                  Username or registered email
                </label>
                <input
                  id="forgot-identifier"
                  type="text"
                  required
                  value={forgotIdentifier}
                  onChange={(e) => setForgotIdentifier(e.target.value)}
                  placeholder="name@ecdoe.org.za"
                  className="w-full px-3.5 py-2.5 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="forgot-password"
                  className="block text-sm font-medium text-[#0F172A] mb-1.5"
                >
                  New password
                </label>
                <input
                  id="forgot-password"
                  type="password"
                  minLength={6}
                  required
                  value={forgotNewPassword}
                  onChange={(e) => setForgotNewPassword(e.target.value)}
                  placeholder="Minimum 6 characters"
                  className="w-full px-3.5 py-2.5 text-sm bg-white border border-[#E2E8F0] rounded-md text-[#0F172A] focus:border-[#0F4C5C] focus:outline-none"
                />
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="w-full py-2.5 px-4 text-sm font-medium text-white bg-[#0F4C5C] hover:bg-[#0B3A47] disabled:opacity-60 rounded-md transition-colors"
              >
                {submitting ? 'Updating password...' : 'Update password'}
              </button>
            </form>
          )}
        </div>
      </main>
    </div>
  );
}
