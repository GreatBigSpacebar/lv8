import React from 'react';
import {
  Archive,
  Ban,
  CheckCircle2,
  Lock,
  Trash2,
} from 'lucide-react';
import { UserStatus } from '../domain/types';

interface StatusLabelProps {
  status: UserStatus;
  className?: string;
}

const STATUS_META: Record<
  UserStatus,
  { color: string; icon: React.ComponentType<{ className?: string }>; label: string }
> = {
  [UserStatus.Active]: {
    color: 'text-[#15803D]',
    icon: CheckCircle2,
    label: 'Active',
  },
  [UserStatus.Locked]: {
    color: 'text-[#B45309]',
    icon: Lock,
    label: 'Locked',
  },
  [UserStatus.Suspended]: {
    color: 'text-[#C2410C]',
    icon: Ban,
    label: 'Suspended',
  },
  [UserStatus.Archived]: {
    color: 'text-[#475569]',
    icon: Archive,
    label: 'Archived',
  },
  [UserStatus.Deleted]: {
    color: 'text-[#B91C1C]',
    icon: Trash2,
    label: 'Deleted',
  },
};

export function StatusLabel({ status, className = '' }: StatusLabelProps) {
  const meta = STATUS_META[status];
  const Icon = meta.icon;
  return (
    <span
      className={`inline-flex items-center gap-1.5 text-xs font-medium whitespace-nowrap shrink-0 ${meta.color} ${className}`}
    >
      <Icon className="w-3.5 h-3.5 shrink-0" />
      <span>{meta.label}</span>
    </span>
  );
}
