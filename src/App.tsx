import React from 'react';
import { ElevateProvider, useElevate } from './context/ElevateContext';
import { AuthScreen } from './components/AuthScreen';
import { WorkspaceShell } from './components/WorkspaceShell';
import { ToastBar } from './components/ToastBar';

function ElevateAppContent() {
  const { ready, currentUser } = useElevate();

  if (!ready) {
    return (
      <div className="min-h-screen bg-[#F6F7F9] flex items-center justify-center">
        <p className="text-sm text-[#64748B]">Loading Elevate...</p>
      </div>
    );
  }

  return (
    <>
      {currentUser ? <WorkspaceShell /> : <AuthScreen />}
      <ToastBar />
    </>
  );
}

export default function App() {
  return (
    <ElevateProvider>
      <ElevateAppContent />
    </ElevateProvider>
  );
}
