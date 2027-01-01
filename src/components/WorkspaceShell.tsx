import React, { useState } from 'react';
import {
  Award,
  Clock,
  LayoutGrid,
  LogOut,
  Menu,
  RotateCcw,
  UserCircle2,
  Users,
  X,
} from 'lucide-react';
import { UserStatus, computeFullName } from '../domain/types';
import { NavSection, useElevate } from '../context/ElevateContext';
import { OverviewView } from './OverviewView';
import { DirectoryView } from './DirectoryView';
import { ProfileView } from './ProfileView';
import { PortfolioView } from './PortfolioView';
import { ActivityView } from './ActivityView';
import { ForcePasswordModal } from './ForcePasswordModal';

const NAV_ITEMS: {
  id: NavSection;
  label: string;
  icon: React.ComponentType<{ className?: string }>;
}[] = [
  { id: 'overview', label: 'Overview', icon: LayoutGrid },
  { id: 'directory', label: 'Directory', icon: Users },
  { id: 'profile', label: 'Profile', icon: UserCircle2 },
  { id: 'portfolio', label: 'Portfolio', icon: Award },
  { id: 'activity', label: 'Activity', icon: Clock },
];

const SECTION_TITLES: Record<NavSection, string> = {
  overview: 'Overview',
  directory: 'Directory',
  profile: 'Profile',
  portfolio: 'Portfolio',
  activity: 'Activity',
};

export function WorkspaceShell() {
  const {
    currentUser,
    activeSection,
    setActiveSection,
    openUserProfile,
    signOut,
    resetWorkspaceData,
    changeStatus,
  } = useElevate();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  if (!currentUser) return null;

  function navigateTo(section: NavSection) {
    if (section === 'profile') {
      openUserProfile(currentUser!.id);
    } else {
      setActiveSection(section);
    }
    setMobileMenuOpen(false);
  }

  function renderNavContent() {
    return (
      <div className="flex flex-col h-full">
        {/* Brand */}
        <div className="h-14 px-5 flex items-center justify-between border-b border-[#E2E8F0]">
          <button
            type="button"
            onClick={() => navigateTo('overview')}
            className="text-lg font-bold tracking-tight text-[#0F172A] whitespace-nowrap shrink-0"
          >
            Elevate
          </button>
          <button
            type="button"
            aria-label="Close navigation"
            onClick={() => setMobileMenuOpen(false)}
            className="lg:hidden p-1 text-[#64748B] hover:text-[#0F172A]"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Navigation links */}
        <nav className="flex-1 px-3 py-4 space-y-1" aria-label="Main navigation">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = activeSection === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => navigateTo(item.id)}
                className={`w-full flex items-center gap-3 px-3 py-2.5 text-sm font-medium rounded-md transition-colors whitespace-nowrap ${
                  active
                    ? 'bg-[#EBF3F5] text-[#0F4C5C]'
                    : 'text-[#475569] hover:text-[#0F172A] hover:bg-[#F1F5F9]'
                }`}
              >
                <Icon className="w-4 h-4 shrink-0" />
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>

        {/* Bottom account controls */}
        <div className="p-4 border-t border-[#E2E8F0] space-y-3">
          <div className="min-w-0">
            <p className="text-sm font-medium text-[#0F172A] truncate">
              {computeFullName(currentUser!)}
            </p>
            <p className="text-xs font-mono text-[#64748B] truncate">
              {currentUser!.credentials.username}
            </p>
          </div>
          <div className="flex flex-col gap-1">
            <button
              type="button"
              onClick={signOut}
              className="w-full flex items-center gap-2 px-2.5 py-2 text-xs font-medium text-[#475569] hover:text-[#0F172A] hover:bg-[#F1F5F9] rounded-md transition-colors"
            >
              <LogOut className="w-3.5 h-3.5 shrink-0" />
              <span>Sign out</span>
            </button>
            <button
              type="button"
              onClick={() => {
                void resetWorkspaceData();
              }}
              className="w-full flex items-center gap-2 px-2.5 py-2 text-xs font-medium text-[#64748B] hover:text-[#0F172A] hover:bg-[#F1F5F9] rounded-md transition-colors"
            >
              <RotateCcw className="w-3.5 h-3.5 shrink-0" />
              <span>Reset demo data</span>
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-[#F6F7F9] flex">
      {/* Desktop sidebar */}
      <aside className="hidden lg:block w-64 shrink-0 bg-white border-r border-[#E2E8F0] sticky top-0 h-screen">
        {renderNavContent()}
      </aside>

      {/* Mobile drawer */}
      {mobileMenuOpen && (
        <div className="fixed inset-0 z-40 lg:hidden flex">
          <div
            className="fixed inset-0 bg-[#0F172A]/40"
            onClick={() => setMobileMenuOpen(false)}
            aria-hidden="true"
          />
          <aside className="relative w-64 max-w-[80vw] bg-white h-full border-r border-[#E2E8F0] z-10">
            {renderNavContent()}
          </aside>
        </div>
      )}

      {/* Main viewport */}
      <div className="flex-1 min-w-0 flex flex-col">
        {/* Top bar */}
        <header className="h-14 sticky top-0 z-20 bg-white border-b border-[#E2E8F0] px-4 sm:px-6 lg:px-8 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              aria-label="Open navigation menu"
              onClick={() => setMobileMenuOpen(true)}
              className="lg:hidden p-1.5 text-[#475569] hover:text-[#0F172A] rounded-md"
            >
              <Menu className="w-5 h-5" />
            </button>
            <div className="flex items-center gap-2 text-sm min-w-0">
              <span className="text-[#64748B] whitespace-nowrap">Elevate</span>
              <span className="text-[#CBD5E1]" aria-hidden="true">/</span>
              <span className="font-medium text-[#0F172A] truncate">
                {SECTION_TITLES[activeSection]}
              </span>
            </div>
          </div>

          <div className="flex items-center gap-4 shrink-0">
            <span className="hidden sm:inline text-xs text-[#64748B] whitespace-nowrap">
              KMP &amp; Ktor MVP Showcase · ECDOE
            </span>
          </div>
        </header>

        {/* Archived recovery banner */}
        {currentUser.status === UserStatus.Archived && (
          <div className="bg-[#F1F5F9] border-b border-[#CBD5E1] px-4 sm:px-6 lg:px-8 py-2.5 flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs text-[#334155]">
            <span>
              Recovery mode: this account is currently archived. Profile edits remain disabled until
              restored.
            </span>
            <button
              type="button"
              onClick={() => changeStatus(currentUser.id, UserStatus.Active)}
              className="font-medium text-[#0F4C5C] hover:underline whitespace-nowrap shrink-0 self-start sm:self-auto"
            >
              Restore account
            </button>
          </div>
        )}

        {/* Active section content */}
        <main className="flex-1 px-4 sm:px-6 lg:px-8 py-7 max-w-[1280px] w-full mx-auto">
          {activeSection === 'overview' && <OverviewView />}
          {activeSection === 'directory' && <DirectoryView />}
          {activeSection === 'profile' && <ProfileView />}
          {activeSection === 'portfolio' && <PortfolioView />}
          {activeSection === 'activity' && <ActivityView />}
        </main>
      </div>

      <ForcePasswordModal />
    </div>
  );
}
