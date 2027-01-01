import React from 'react';
import { X } from 'lucide-react';
import { useElevate } from '../context/ElevateContext';

export function ToastBar() {
  const { toast, clearToast } = useElevate();
  if (!toast) return null;

  const palette =
    toast.kind === 'error'
      ? 'bg-[#FEF2F2] text-[#991B1B] border-[#FECACA]'
      : toast.kind === 'success'
        ? 'bg-[#F0FDF4] text-[#166534] border-[#BBF7D0]'
        : 'bg-white text-[#0F172A] border-[#CBD5E1]';

  return (
    <div className="fixed bottom-5 right-5 z-50 max-w-sm">
      <div
        role="status"
        className={`flex items-start gap-3 px-4 py-3 text-sm border rounded-md shadow-sm ${palette}`}
      >
        <p className="flex-1 leading-snug">{toast.text}</p>
        <button
          type="button"
          aria-label="Dismiss notification"
          onClick={clearToast}
          className="text-current opacity-70 hover:opacity-100 shrink-0 mt-0.5"
        >
          <X className="w-4 h-4" />
        </button>
      </div>
    </div>
  );
}
